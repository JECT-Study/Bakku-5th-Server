package com.ject.user.application.service;

import com.ject.user.application.dto.MemberSummary;
import com.ject.user.application.dto.MyNoShows;
import com.ject.user.application.dto.MyNoShows.MyNoShow;
import com.ject.user.application.dto.NoShowSummary;
import com.ject.user.application.port.MemberRepository;
import com.ject.user.application.port.NoShowAppointmentPort;
import com.ject.user.application.port.NoShowAppointmentPort.NoShowAppointmentView;
import com.ject.user.application.port.NoShowRecordRepository;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.NoShowRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 내 노쇼 기록 조회 (MB-8, G-03-1 동작 5).
 * 못 만난 이유 원본은 교환이 갖고 있고 인정 여부는 회원이 갖고 있어(결정 B9) 두 쪽을 약속 id로 맞춘다.
 * <p>
 * 처리 상태는 인정 기록이 있는지로 정한다. 인정된 기록은 CONFIRMED, 인정을 취소한 기록은 DISMISSED(기각),
 * 상대가 지목했지만 기록이 없으면 PENDING(확인 중)이다. 이의 제기를 받아들여 인정을 취소하는 것이 기각이다 (H-03-1).
 */
@Service
@Transactional(readOnly = true)
public class NoShowQueryService {

    /** 한 사람의 노쇼 기록은 많지 않아 다 읽고 자른다. 커서보다 큰 목록이 오면 페이지로 나눠 준다 */
    private static final int MAX_SIZE = 50;

    private final NoShowRecordRepository noShowRecordRepository;
    private final NoShowAppointmentPort noShowAppointmentPort;
    private final MemberRepository memberRepository;

    public NoShowQueryService(NoShowRecordRepository noShowRecordRepository,
                              NoShowAppointmentPort noShowAppointmentPort, MemberRepository memberRepository) {
        this.noShowRecordRepository = noShowRecordRepository;
        this.noShowAppointmentPort = noShowAppointmentPort;
        this.memberRepository = memberRepository;
    }

    /**
     * 내 노쇼 기록 목록. 약속이 늦은 순이고, 일시를 정하지 않은 약속은 뒤로 보낸다.
     *
     * @param cursorAppointmentId 이전 페이지 마지막 줄의 약속 id. 첫 페이지면 null
     */
    public MyNoShows getMyNoShows(Long memberId, Long cursorAppointmentId, int size) {
        List<MyNoShow> all = merge(memberId);
        int from = indexAfter(all, cursorAppointmentId);
        int limit = Math.clamp(size, 1, MAX_SIZE);
        List<MyNoShow> page = all.subList(from, Math.min(from + limit, all.size()));
        boolean hasNext = from + page.size() < all.size();
        Long nextAppointmentId = hasNext ? page.getLast().appointmentId() : null;
        return new MyNoShows(List.copyOf(page), nextAppointmentId, hasNext);
    }

    /**
     * 내 프로필에 보여주는 인정 N회 · 확인 중 N건.
     */
    public NoShowSummary getSummary(Long memberId) {
        List<NoShowRecord> records = noShowRecordRepository.findAllByMemberId(memberId);
        int confirmed = (int) records.stream().filter(NoShowRecord::isActive).count();
        Set<Long> decided = records.stream().map(NoShowRecord::getAppointmentId).collect(Collectors.toSet());
        int pending = (int) noShowAppointmentPort.findReportedAgainst(memberId).stream()
                .map(NoShowAppointmentView::appointmentId)
                .distinct()
                .filter(appointmentId -> !decided.contains(appointmentId))
                .count();
        return new NoShowSummary(confirmed, pending);
    }

    /**
     * 지목된 약속과 인정 기록을 약속 id로 합친다. 지목 기록 없이 운영자가 인정한 건도 약속 정보를 채워 함께 보여준다.
     */
    private List<MyNoShow> merge(Long memberId) {
        Map<Long, NoShowRecord> recordsByAppointmentId = noShowRecordRepository.findAllByMemberId(memberId).stream()
                .collect(Collectors.toMap(NoShowRecord::getAppointmentId, Function.identity(),
                        (left, right) -> left, LinkedHashMap::new));
        Map<Long, NoShowAppointmentView> appointments = new LinkedHashMap<>();
        for (NoShowAppointmentView reported : noShowAppointmentPort.findReportedAgainst(memberId)) {
            appointments.putIfAbsent(reported.appointmentId(), reported);
        }
        List<Long> missing = recordsByAppointmentId.keySet().stream()
                .filter(appointmentId -> !appointments.containsKey(appointmentId))
                .toList();
        for (NoShowAppointmentView found : noShowAppointmentPort.findByIds(memberId, missing)) {
            appointments.putIfAbsent(found.appointmentId(), found);
        }

        Map<Long, String> nicknames = nicknamesOf(appointments.values());
        List<MyNoShow> merged = new ArrayList<>();
        appointments.forEach((appointmentId, appointment) -> {
            NoShowRecord record = recordsByAppointmentId.get(appointmentId);
            merged.add(new MyNoShow(record == null ? null : record.getId(), appointmentId,
                    appointment.scheduledAt(), appointment.placeName(),
                    nicknames.getOrDefault(appointment.counterpartId(), MemberSummary.WITHDRAWN_NICKNAME),
                    statusOf(record)));
        });
        merged.sort(Comparator.comparing(MyNoShow::scheduledAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(MyNoShow::appointmentId, Comparator.reverseOrder()));
        return merged;
    }

    private String statusOf(NoShowRecord record) {
        if (record == null) {
            return "PENDING";
        }
        return record.isActive() ? "CONFIRMED" : "DISMISSED";
    }

    /**
     * 탈퇴한 상대는 "탈퇴한 사용자"로 보여준다 (결정 B8).
     */
    private Map<Long, String> nicknamesOf(Collection<NoShowAppointmentView> appointments) {
        Set<Long> counterpartIds = appointments.stream()
                .map(NoShowAppointmentView::counterpartId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (counterpartIds.isEmpty()) {
            return Map.of();
        }
        return memberRepository.findAllByIds(counterpartIds).stream()
                .collect(Collectors.toMap(Member::getId, member -> MemberSummary.from(member).nickname()));
    }

    /**
     * 커서가 가리키는 약속 다음 줄의 위치. 커서가 없거나 그 사이에 기록이 바뀌어 찾을 수 없으면 처음부터 준다.
     */
    private int indexAfter(List<MyNoShow> all, Long cursorAppointmentId) {
        if (cursorAppointmentId == null) {
            return 0;
        }
        for (int index = 0; index < all.size(); index++) {
            if (cursorAppointmentId.equals(all.get(index).appointmentId())) {
                return index + 1;
            }
        }
        return 0;
    }
}
