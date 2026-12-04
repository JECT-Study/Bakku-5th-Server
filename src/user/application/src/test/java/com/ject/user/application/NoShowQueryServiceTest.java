package com.ject.user.application;

import com.ject.user.application.dto.MyNoShows;
import com.ject.user.application.dto.MyNoShows.MyNoShow;
import com.ject.user.application.dto.NoShowSummary;
import com.ject.user.application.port.NoShowAppointmentPort.NoShowAppointmentView;
import com.ject.user.application.service.NoShowQueryService;
import com.ject.user.domain.domain.BirthDate;
import com.ject.user.domain.domain.Gender;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.Nickname;
import com.ject.user.domain.domain.NoShowRecord;
import com.ject.user.domain.domain.SocialProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoShowQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T03:00:00Z");
    private static final Instant JOINED_AT = Instant.parse("2026-11-01T03:00:00Z");

    private FakeNoShowRecordRepository noShowRecordRepository;
    private FakeNoShowAppointmentPort noShowAppointmentPort;
    private FakeMemberRepository memberRepository;
    private NoShowQueryService noShowQueryService;
    private Long memberId;
    private Long counterpartId;

    @BeforeEach
    void setUp() {
        noShowRecordRepository = new FakeNoShowRecordRepository();
        noShowAppointmentPort = new FakeNoShowAppointmentPort();
        memberRepository = new FakeMemberRepository();
        noShowQueryService = new NoShowQueryService(noShowRecordRepository, noShowAppointmentPort, memberRepository);
        memberId = saveMember("쿠로미덕후");
        counterpartId = saveMember("하치와레러버");
    }

    @Test
    @DisplayName("상대가 지목만 한 건은 확인 중으로, 운영자가 인정한 건은 인정으로 보여준다")
    void getMyNoShows() {
        // given
        reported(412L, NOW.minusSeconds(86400));
        reported(413L, NOW.minusSeconds(172800));
        confirm(413L);

        // when
        List<MyNoShow> items = noShowQueryService.getMyNoShows(memberId, null, 20).items();

        // then
        assertEquals(2, items.size());
        assertEquals(412L, items.getFirst().appointmentId());
        assertEquals("PENDING", items.getFirst().status());
        assertNull(items.getFirst().noShowId());
        assertEquals("하치와레러버", items.getFirst().counterpartNickname());
        assertEquals("홍대입구역 9번 출구", items.getFirst().placeName());
        assertEquals(413L, items.getLast().appointmentId());
        assertEquals("CONFIRMED", items.getLast().status());
        assertEquals(1L, items.getLast().noShowId());
    }

    @Test
    @DisplayName("인정을 취소한 건은 기각으로 보여준다")
    void getMyNoShows_dismissed() {
        // given
        reported(412L, NOW.minusSeconds(86400));
        NoShowRecord record = confirm(412L);
        record.cancel(NOW);
        noShowRecordRepository.update(record);

        // when
        List<MyNoShow> items = noShowQueryService.getMyNoShows(memberId, null, 20).items();

        // then
        assertEquals(1, items.size());
        assertEquals("DISMISSED", items.getFirst().status());
    }

    @Test
    @DisplayName("지목 기록이 없이 인정된 건도 약속 정보를 채워 보여준다")
    void getMyNoShows_confirmedWithoutReport() {
        // given
        noShowAppointmentPort.addWithoutReport(
                new NoShowAppointmentView(500L, counterpartId, NOW.minusSeconds(3600), "서울역 3번 출구", null));
        confirm(500L);

        // when
        List<MyNoShow> items = noShowQueryService.getMyNoShows(memberId, null, 20).items();

        // then
        assertEquals(1, items.size());
        assertEquals("서울역 3번 출구", items.getFirst().placeName());
        assertEquals("CONFIRMED", items.getFirst().status());
    }

    @Test
    @DisplayName("탈퇴한 상대는 '탈퇴한 사용자'로 보여준다")
    void getMyNoShows_withdrawnCounterpart() {
        // given
        Member counterpart = memberRepository.findById(counterpartId).orElseThrow();
        counterpart.withdraw(NOW);
        memberRepository.save(counterpart);
        reported(412L, NOW.minusSeconds(86400));

        // when
        List<MyNoShow> items = noShowQueryService.getMyNoShows(memberId, null, 20).items();

        // then
        assertEquals("탈퇴한 사용자", items.getFirst().counterpartNickname());
    }

    @Test
    @DisplayName("약속 일시가 늦은 순이고, 일시를 정하지 않은 약속은 뒤로 보낸다")
    void getMyNoShows_order() {
        // given
        reported(412L, NOW.minusSeconds(86400));
        reported(413L, NOW.minusSeconds(3600));
        reported(414L, null);

        // when
        List<MyNoShow> items = noShowQueryService.getMyNoShows(memberId, null, 20).items();

        // then
        assertEquals(List.of(413L, 412L, 414L), items.stream().map(MyNoShow::appointmentId).toList());
    }

    @Test
    @DisplayName("커서로 다음 페이지를 이어서 준다")
    void getMyNoShows_cursor() {
        // given
        reported(412L, NOW.minusSeconds(3600));
        reported(413L, NOW.minusSeconds(86400));
        reported(414L, NOW.minusSeconds(172800));

        // when
        MyNoShows first = noShowQueryService.getMyNoShows(memberId, null, 2);

        // then
        assertEquals(List.of(412L, 413L), first.items().stream().map(MyNoShow::appointmentId).toList());
        assertTrue(first.hasNext());
        assertEquals(413L, first.nextAppointmentId());

        // when
        MyNoShows second = noShowQueryService.getMyNoShows(memberId, first.nextAppointmentId(), 2);

        // then
        assertEquals(List.of(414L), second.items().stream().map(MyNoShow::appointmentId).toList());
        assertFalse(second.hasNext());
        assertNull(second.nextAppointmentId());
    }

    @Test
    @DisplayName("요약은 인정된 수와 확인 중인 수를 센다")
    void getSummary() {
        // given
        reported(412L, NOW.minusSeconds(86400));
        reported(413L, NOW.minusSeconds(172800));
        reported(414L, NOW.minusSeconds(259200));
        confirm(413L);
        NoShowRecord dismissed = confirm(414L);
        dismissed.cancel(NOW);
        noShowRecordRepository.update(dismissed);

        // when
        NoShowSummary summary = noShowQueryService.getSummary(memberId);

        // then
        assertEquals(1, summary.confirmedCount());
        assertEquals(1, summary.pendingCount());
    }

    @Test
    @DisplayName("기록이 없으면 빈 목록과 0건을 준다")
    void empty() {
        // given · when · then
        assertTrue(noShowQueryService.getMyNoShows(memberId, null, 20).items().isEmpty());
        assertEquals(new NoShowSummary(0, 0), noShowQueryService.getSummary(memberId));
    }

    private void reported(Long appointmentId, Instant scheduledAt) {
        noShowAppointmentPort.addReported(new NoShowAppointmentView(appointmentId, counterpartId, scheduledAt,
                "홍대입구역 9번 출구", NOW));
    }

    private NoShowRecord confirm(Long appointmentId) {
        return noShowRecordRepository
                .saveIfAbsent(NoShowRecord.confirm(memberId, appointmentId, null, NOW))
                .orElseThrow();
    }

    private Long saveMember(String nickname) {
        Member member = Member.restore(null, SocialProvider.KAKAO, "hash-" + nickname, new Nickname(nickname),
                new BirthDate(LocalDate.of(2001, 3, 15)), Gender.FEMALE, MemberStatus.ACTIVE, null, 0, false,
                JOINED_AT, null, null, JOINED_AT, null);
        return memberRepository.save(member).getId();
    }
}
