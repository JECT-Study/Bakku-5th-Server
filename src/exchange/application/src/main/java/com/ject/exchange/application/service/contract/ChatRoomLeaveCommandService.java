package com.ject.exchange.application.service.contract;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.exchange.application.contract.ChatRoomLeaveAction;
import com.ject.exchange.application.contract.ChatRoomLeaveCommand;
import com.ject.exchange.application.contract.ChatRoomLeaveResult;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.ExchangeRepository;
import com.ject.exchange.domain.repository.PostLockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * CH-7 참여자 퇴장 시 실제 처리 시점의 약속·교환 상태를 잠금 아래 재판정한다 (#183)
 */
@Service
@RequiredArgsConstructor
public class ChatRoomLeaveCommandService implements ChatRoomLeaveCommand {

    private final ExchangeRepository exchangeRepository;
    private final AppointmentRepository appointmentRepository;
    private final PostLockRepository postLockRepository;
    private final PostPort postPort;
    private final ServiceTime serviceTime;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public ChatRoomLeaveResult leave(Long exchangeId, Long leavingMemberId) {
        Long postId = exchangeRepository.findPostIdOf(exchangeId)
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.EXCHANGE_NOT_FOUND));
        // 잠금 전 후보 확정 약속 ID를 lock target과 함께 보존해, 잠금 뒤 재조회한 ID와 그대로 비교한다
        Optional<Long> candidateAppointmentId = appointmentRepository.findConfirmedIdByExchangeId(exchangeId);
        List<Long> candidateRelatedPostIds = candidateAppointmentId
                .map(appointmentRepository::findPostIdsOf)
                .orElse(List.of());
        List<Long> lockTargets = Stream.concat(Stream.of(postId), candidateRelatedPostIds.stream())
                .distinct().toList();
        postLockRepository.lockAll(lockTargets);

        Exchange exchange = exchangeRepository.findByIdForUpdate(exchangeId)
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.EXCHANGE_NOT_FOUND));
        if (!exchange.isParticipant(leavingMemberId)) {
            throw new ExchangeException(ExchangeErrorCode.NOT_EXCHANGE_PARTICIPANT);
        }
        if (exchange.getStatus() != ExchangeStatus.ACTIVE) {
            return new ChatRoomLeaveResult(ChatRoomLeaveAction.NONE, List.of());
        }

        Optional<Long> confirmedAppointmentId = appointmentRepository.findConfirmedIdByExchangeId(exchangeId);
        validateConfirmedAppointmentUnchanged(candidateAppointmentId, confirmedAppointmentId, exchangeId);
        if (confirmedAppointmentId.isEmpty()) {
            return new ChatRoomLeaveResult(ChatRoomLeaveAction.NONE, List.of());
        }
        List<Long> relatedPostIds = appointmentRepository.findPostIdsOf(confirmedAppointmentId.get());
        validateLockedScope(lockTargets, relatedPostIds, exchangeId);

        Appointment appointment = appointmentRepository.findByIdForUpdate(confirmedAppointmentId.get())
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.APPOINTMENT_NOT_FOUND));
        Instant now = serviceTime.now();
        Instant opensAt = appointment.confirmationOpensAt();
        boolean confirmationOpened = opensAt != null && !now.isBefore(opensAt);
        return confirmationOpened
                ? completeByLeave(exchange, appointment, leavingMemberId, now, relatedPostIds)
                : cancelByLeave(appointment, leavingMemberId, now, relatedPostIds);
    }

    /**
     * 잠금 뒤 재조회한 CONFIRMED 약속 ID가 잠금 전 후보 ID와 다르면, 관련 글 집합이 같아 보여도 부분 처리하지
     * 않고 즉시 실패시켜 트랜잭션을 롤백한다 (드문 경합, plan.md 잠금 범위 보정)
     */
    private static void validateConfirmedAppointmentUnchanged(Optional<Long> candidateAppointmentId,
                                                               Optional<Long> confirmedAppointmentId,
                                                               Long exchangeId) {
        if (!candidateAppointmentId.equals(confirmedAppointmentId)) {
            throw new IllegalStateException(
                    "나가기 처리 중 확정 약속 ID가 바뀌었습니다. exchangeId=" + exchangeId);
        }
    }

    /**
     * 잠금 뒤 재판정한 확정 약속의 관련 글이 미리 잠근 범위를 벗어나면 부분 잠금을 추가하지 않고 즉시 실패시켜
     * 트랜잭션을 롤백한다 (드문 경합)
     */
    private static void validateLockedScope(List<Long> lockTargets, List<Long> relatedPostIds, Long exchangeId) {
        if (!lockTargets.containsAll(relatedPostIds)) {
            throw new IllegalStateException(
                    "나가기 처리 중 확정 약속의 관련 글 잠금 범위가 바뀌었습니다. exchangeId=" + exchangeId);
        }
    }

    /**
     * 질문 전 확정 약속 취소. 기존 취소 정책(약속 취소 · post release)을 재사용한다
     */
    private ChatRoomLeaveResult cancelByLeave(Appointment appointment, Long leavingMemberId, Instant now,
                                              List<Long> relatedPostIds) {
        Appointment canceled = appointment.cancel(leavingMemberId, now);
        postPort.release(relatedPostIds);
        Appointment saved = appointmentRepository.save(canceled);
        eventPublisher.publishEvent(new AppointmentCanceled(saved.getId(), saved.getExchangeId(), relatedPostIds,
                AppointmentCancellationSource.CHAT_ROOM_LEAVE, now));
        return new ChatRoomLeaveResult(ChatRoomLeaveAction.APPOINTMENT_CANCELED, List.of());
    }

    /**
     * 질문 후 무응답 나가기로 자동 완료. 교환 · 약속 · 글을 완료하고 완료 이벤트를 한 번 발행한다
     */
    private ChatRoomLeaveResult completeByLeave(Exchange exchange, Appointment appointment, Long leavingMemberId,
                                                Instant now, List<Long> relatedPostIds) {
        Appointment completed = appointment.completeByChatRoomLeave(leavingMemberId, now);
        postPort.complete(relatedPostIds);
        exchangeRepository.save(exchange.complete(now));
        appointmentRepository.save(completed);
        eventPublisher.publishEvent(new ExchangeCompleted(completed.getId(),
                List.of(completed.getProposerUserId(), completed.getReceiverUserId()), true));
        eventPublisher.publishEvent(new ExchangeTimelineCompleted(completed.getId(), exchange.getId(),
                relatedPostIds, true, now));
        return new ChatRoomLeaveResult(ChatRoomLeaveAction.EXCHANGE_COMPLETED, relatedPostIds);
    }
}
