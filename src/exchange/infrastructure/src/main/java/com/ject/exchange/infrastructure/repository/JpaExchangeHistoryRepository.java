package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.history.ExchangeHistory;
import com.ject.exchange.domain.domain.history.ExchangeHistoryCursor;
import com.ject.exchange.domain.domain.history.ExchangeHistoryFilter;
import com.ject.exchange.domain.domain.history.ExchangeHistoryOfferedItem;
import com.ject.exchange.domain.repository.ExchangeHistoryRepository;
import com.ject.exchange.infrastructure.entity.AppointmentEntity;
import com.ject.exchange.infrastructure.entity.ExchangeEntity;
import com.ject.exchange.infrastructure.entity.OfferedItemEntity;
import com.ject.exchange.infrastructure.jpa.AppointmentConfirmationEntityRepository;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import com.ject.exchange.infrastructure.jpa.ExchangeEntityRepository;
import com.ject.exchange.infrastructure.jpa.OfferedItemEntityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 교환 내역 목록 후보를 완료(Exchange.completedAt)·종료 약속(대표 resolvedAt) 두 갈래로 모아 keyset으로
 * 페이지를 자른다. 각 갈래는 조회자 참여 조건을 포함한 집계 쿼리 한 번씩이라 목록 길이와 무관하게 쿼리 수가
 * 고정된다 (G-04-1, AC-8)
 */
@Repository
@RequiredArgsConstructor
public class JpaExchangeHistoryRepository implements ExchangeHistoryRepository {

    private static final Set<AppointmentStatus> TERMINAL_STATUSES =
            EnumSet.of(AppointmentStatus.NOT_MET, AppointmentStatus.CANCELED);
    private static final Comparator<CandidateRow> CANDIDATE_ORDER = Comparator
            .comparing(CandidateRow::resolvedAt)
            .thenComparing(CandidateRow::exchangeId)
            .reversed();

    private final ExchangeEntityRepository exchangeEntityRepository;
    private final OfferedItemEntityRepository offeredItemEntityRepository;
    private final AppointmentEntityRepository appointmentEntityRepository;
    private final AppointmentConfirmationEntityRepository appointmentConfirmationEntityRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ExchangeHistory> findPage(Long viewerId, ExchangeHistoryFilter filter, ExchangeHistoryCursor cursor,
                                           int size) {
        // 각 갈래를 DB에서 keyset + LIMIT(size + 1)로만 가져온다. 합친 뒤에도 최대 2*(size + 1)건이라
        // 전체 내역 크기와 무관하게 메모리 사용이 고정된다 (review-1)
        List<CandidateRow> page = candidatesOf(viewerId, filter, cursor, size).stream()
                .sorted(CANDIDATE_ORDER)
                .limit((long) size + 1)
                .toList();
        if (page.isEmpty()) {
            return List.of();
        }

        List<Long> exchangeIds = page.stream().map(CandidateRow::exchangeId).toList();
        Map<Long, ExchangeEntity> exchangesById = exchangeEntityRepository.findAllById(exchangeIds).stream()
                .collect(Collectors.toMap(ExchangeEntity::getId, Function.identity()));
        Map<Long, List<OfferedItemEntity>> offeredItemsByExchangeId = offeredItemEntityRepository
                .findByExchange_IdInOrderBySortOrderAsc(exchangeIds).stream()
                .collect(Collectors.groupingBy(item -> item.getExchange().getId()));
        Set<Long> autoCompletedExchangeIds = autoCompletedExchangeIdsOf(exchangeIds);

        return page.stream()
                .map(row -> toExchangeHistory(row, exchangesById.get(row.exchangeId()),
                        offeredItemsByExchangeId.getOrDefault(row.exchangeId(), List.of()),
                        autoCompletedExchangeIds.contains(row.exchangeId())))
                .toList();
    }

    /**
     * 완료 갈래와 종료 약속 갈래를 필터에 맞게 모은다. ALL은 둘 다, 아니면 해당 갈래만 쿼리한다. 각 갈래는
     * DB에서 keyset cursor 조건과 LIMIT(size + 1)을 이미 적용해 가져오므로, 두 갈래를 합친 뒤 다시 정렬·
     * 절단해도 전체 내역을 적재하지 않는다 (review-1, AC-6, AC-8)
     */
    private List<CandidateRow> candidatesOf(Long viewerId, ExchangeHistoryFilter filter, ExchangeHistoryCursor cursor,
                                             int size) {
        PageRequest limit = PageRequest.of(0, size + 1);
        List<CandidateRow> candidates = new ArrayList<>();
        if (filter == ExchangeHistoryFilter.ALL || filter == ExchangeHistoryFilter.COMPLETED) {
            List<Object[]> rows = cursor == null
                    ? exchangeEntityRepository.findCompletedCandidateRows(viewerId, ExchangeStatus.COMPLETED, limit)
                    : exchangeEntityRepository.findCompletedCandidateRowsAfterCursor(
                            viewerId, ExchangeStatus.COMPLETED, cursor.resolvedAt(), cursor.exchangeId(), limit);
            for (Object[] row : rows) {
                candidates.add(new CandidateRow((Long) row[0], (Instant) row[1], true));
            }
        }
        if (filter == ExchangeHistoryFilter.ALL || filter == ExchangeHistoryFilter.NOT_MET_OR_CANCELED) {
            List<Object[]> rows = cursor == null
                    ? appointmentEntityRepository.findTerminalCandidateRows(
                            viewerId, ExchangeStatus.COMPLETED, TERMINAL_STATUSES, limit)
                    : appointmentEntityRepository.findTerminalCandidateRowsAfterCursor(
                            viewerId, ExchangeStatus.COMPLETED, TERMINAL_STATUSES,
                            cursor.resolvedAt(), cursor.exchangeId(), limit);
            for (Object[] row : rows) {
                candidates.add(new CandidateRow((Long) row[0], (Instant) row[1], false));
            }
        }
        return candidates;
    }

    /**
     * 완료 약속이 있고 그 약속에 응답이 하나도 없으면(3일 무응답) 자동 완료다. 약속 없이 completeManually된
     * 완료는 애초에 완료 약속이 없어 이 집합에 들지 않는다 (AC-1, AC-2)
     */
    private Set<Long> autoCompletedExchangeIdsOf(List<Long> exchangeIds) {
        List<AppointmentEntity> completedAppointments =
                appointmentEntityRepository.findByExchangeIdInAndStatus(exchangeIds, AppointmentStatus.COMPLETED);
        if (completedAppointments.isEmpty()) {
            return Set.of();
        }
        List<Long> appointmentIds = completedAppointments.stream().map(AppointmentEntity::getId).toList();
        Set<Long> appointmentIdsWithReply = appointmentConfirmationEntityRepository
                .findByAppointmentIdInOrderByAnsweredAtAscIdAsc(appointmentIds).stream()
                .map(confirmation -> confirmation.getAppointment().getId())
                .collect(Collectors.toSet());
        return completedAppointments.stream()
                .filter(appointment -> !appointmentIdsWithReply.contains(appointment.getId()))
                .map(AppointmentEntity::getExchangeId)
                .collect(Collectors.toSet());
    }

    private static ExchangeHistory toExchangeHistory(CandidateRow row, ExchangeEntity exchange,
                                                      List<OfferedItemEntity> offeredItems, boolean autoCompleted) {
        List<ExchangeHistoryOfferedItem> items = offeredItems.stream()
                .map(item -> new ExchangeHistoryOfferedItem(item.getSourcePostId(), item.getName()))
                .toList();
        return new ExchangeHistory(row.exchangeId(), exchange.getPostId(), exchange.getOfferType(), items,
                exchange.getRequestUserId(), exchange.getOwnerId(), row.completed(), row.resolvedAt(),
                row.completed() && autoCompleted);
    }

    private record CandidateRow(Long exchangeId, Instant resolvedAt, boolean completed) {}
}
