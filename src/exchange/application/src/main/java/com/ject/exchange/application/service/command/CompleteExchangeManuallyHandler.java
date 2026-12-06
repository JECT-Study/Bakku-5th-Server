package com.ject.exchange.application.service.command;

import com.ject.common.core.cqrs.command.CommandHandler;
import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.AppointmentProposalResolution;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.exchange.application.dto.command.CompleteExchangeManuallyCommand;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.port.ChatRoomPort;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.application.port.PostStatusRejectedException;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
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
import java.util.Set;

/**
 * 게시글 작성자가 후보를 선택해 대상 글과 교환을 완료한다. 같은 글에 걸린 진행 중(PROPOSED) 약속 제안은 취소한다
 * (G-02-3, AC-3~AC-11)
 */
@Service
@RequiredArgsConstructor
public class CompleteExchangeManuallyHandler implements CommandHandler<CompleteExchangeManuallyCommand, Long> {

    private final ExchangeRepository exchangeRepository;
    private final AppointmentRepository appointmentRepository;
    private final PostLockRepository postLockRepository;
    private final PostPort postPort;
    private final ChatRoomPort chatRoomPort;
    private final ServiceTime serviceTime;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public Long handle(CompleteExchangeManuallyCommand command) {
        // 대상 글을 먼저 잠그고, 그 안에서 선택 교환을 처음 읽는다 (application 규약 "동시 변경 보호")
        postLockRepository.lockAll(List.of(command.postId()));
        Exchange exchange = exchangeRepository.findByIdForUpdate(command.exchangeId())
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.EXCHANGE_NOT_FOUND));

        // 같은 선택의 재요청은 다른 검증 없이 성공 no-op으로 끝낸다 (spec 결정 2)
        if (exchange.getPostId().equals(command.postId()) && exchange.getOwnerId().equals(command.ownerId())
                && exchange.getStatus() == ExchangeStatus.COMPLETED) {
            return exchange.getId();
        }
        validateCandidate(exchange, command.postId());
        validateTargetPost(command.postId(), command.ownerId());
        validateRequesterPresent(exchange);

        Instant now = serviceTime.now();
        Exchange completed = exchange.completeManually(command.ownerId(), now);
        // post 요청이 실패하면 교환도 완료되지 않아야 하므로 저장보다 먼저 요청한다 (기존 완료 흐름과 같음)
        completeDirectly(command.postId(), command.ownerId());
        exchangeRepository.save(completed);
        cancelPendingProposalsOn(command.postId(), now);
        eventPublisher.publishEvent(new ExchangeCompleted(completed.getId(),
                List.of(completed.getRequestUserId(), completed.getOwnerId()), true));
        eventPublisher.publishEvent(new ExchangeTimelineCompleted(completed.getId(), completed.getId(),
                List.of(command.postId()), true, now));
        return completed.getId();
    }

    /**
     * 선택 교환이 대상 게시글의 요청이 아니거나, 같은 게시글의 다른 교환이 이미 완료됐으면 유효한 후보가 아니다 (AC-5, AC-10)
     */
    private void validateCandidate(Exchange exchange, Long postId) {
        if (!exchange.getPostId().equals(postId)
                || exchangeRepository.existsCompletedByPostIdExcludingExchange(postId, exchange.getId())) {
            throw new ExchangeException(ExchangeErrorCode.INVALID_COMPLETION_CANDIDATE);
        }
    }

    /**
     * post 직접 완료가 경쟁 상태로 거부되면 EXCHANGE_005로 변환한다 (AC-1)
     */
    private void completeDirectly(Long postId, Long ownerId) {
        try {
            postPort.completeDirectly(postId, ownerId);
        } catch (PostStatusRejectedException rejected) {
            throw new ExchangeException(ExchangeErrorCode.POST_NOT_REQUESTABLE);
        }
    }

    /**
     * 대상 글이 존재하고, 요청한 회원이 그 글의 작성자이며, 교환 가능 상태인지 검증한다 (AC-3, AC-4)
     */
    private void validateTargetPost(Long postId, Long ownerId) {
        PostInfo post = postPort.findById(postId)
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.POST_NOT_FOUND));
        if (!post.ownerId().equals(ownerId)) {
            throw new ExchangeException(ExchangeErrorCode.NOT_POST_OWNER);
        }
        if (post.status() != PostInfo.Status.AVAILABLE) {
            throw new ExchangeException(ExchangeErrorCode.POST_NOT_REQUESTABLE);
        }
    }

    /**
     * 완료 처리 직전 요청자가 채팅방에 현재 남아 있는지 다시 검증한다. 후보 조회와 완료 요청 사이 상대가 나간
     * 경쟁 상황에서도 AC-5를 보장한다
     */
    private void validateRequesterPresent(Exchange exchange) {
        boolean present = chatRoomPort.findNotificationSettingByExchangeId(exchange.getId())
                .map(setting -> setting.participants().stream()
                        .anyMatch(participant -> participant.memberId().equals(exchange.getRequestUserId())))
                .orElse(false);
        if (!present) {
            throw new ExchangeException(ExchangeErrorCode.INVALID_COMPLETION_CANDIDATE);
        }
    }

    /**
     * 같은 글에 걸린 진행 중(PROPOSED) 약속 제안만 잠그고 재검증해 취소한다. 각 전이에 기존 제안 카드 종료
     * 이벤트(AppointmentProposalResolved)만 발행한다 (AC-9)
     */
    private void cancelPendingProposalsOn(Long postId, Instant now) {
        List<Long> proposalIds = appointmentRepository.findIdsByPostIdAndStatuses(postId,
                Set.of(AppointmentStatus.PROPOSED));
        for (Long appointmentId : proposalIds) {
            appointmentRepository.findByIdForUpdate(appointmentId)
                    .filter(appointment -> appointment.getStatus() == AppointmentStatus.PROPOSED)
                    .ifPresent(appointment -> cancelProposal(appointment, now));
        }
    }

    private void cancelProposal(Appointment appointment, Instant now) {
        Appointment canceled = appointment.cancelForPostCleanup(now);
        appointmentRepository.save(canceled);
        eventPublisher.publishEvent(new AppointmentProposalResolved(appointment.getId(), appointment.getExchangeId(),
                AppointmentProposalResolution.WITHDRAWN, now));
    }
}
