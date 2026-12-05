package com.ject.exchange.application.event;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentCanceledByMemberWithdrawal;
import com.ject.common.event.exchange.AppointmentCancellationSource;
import com.ject.common.event.exchange.AppointmentConfirmed;
import com.ject.common.event.exchange.AppointmentProposalResolution;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.common.event.exchange.AppointmentProposed;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.exchange.application.dto.dto.ChatRoomNotificationSetting;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.port.ChatRoomPort;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.ConfirmationAnswer;
import com.ject.exchange.domain.domain.appointment.vo.ConfirmationReply;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.ExchangeRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 교환·약속 BC가 이미 발행하는 semantic event(#204)를 받아 {@code NotificationRequested}로 옮긴다.
 * Handler가 직접 발행하지 않는 이유는, Handler 생성자가 테스트 Fake로 고정된 인자 수를 쓰고 있어 새 Port
 * 의존성(ChatRoomPort 알림 설정 조회·PostPort)을 추가하면 기존 테스트 컴파일이 깨지기 때문이다. 이 리스너는
 * 새 빈이라 그 제약이 없다 (#222).
 * <p>
 * semantic event는 원본 Command 트랜잭션 안에서 발행되고, chat의 #204 리스너와 같은 방식(커밋 뒤 처리)으로
 * 이 리스너도 {@code @TransactionalEventListener}로 받는다. 실패는 로그로만 남기고 원본 트랜잭션은 이미
 * 커밋된 뒤라 영향이 없다 (AC-13).
 */
@Component
@RequiredArgsConstructor
public class AppointmentNotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(AppointmentNotificationEventListener.class);

    /** {@code NotificationMessages.PRODUCT_NAME}과 같은 값. notification 모듈에 의존하지 않으려고 문자열로 공유한다 */
    private static final String PRODUCT_NAME_PARAM = "productName";

    private static final Duration REMINDER_LEAD = Duration.ofMinutes(30);

    private final AppointmentRepository appointmentRepository;
    private final ExchangeRepository exchangeRepository;
    private final PostPort postPort;
    private final ChatRoomPort chatRoomPort;
    private final ApplicationEventPublisher eventPublisher;
    private final ServiceTime serviceTime;

    @TransactionalEventListener
    public void onProposed(AppointmentProposed event) {
        try {
            Appointment appointment = appointmentRepository.findById(event.appointmentId()).orElse(null);
            if (appointment == null) {
                log.error("제안 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", event.appointmentId());
                return;
            }
            RoomContext room = roomContextOf(event.exchangeId());
            if (room == null) {
                return;
            }
            notify(NotificationType.APPOINTMENT_PROPOSED, appointment.getReceiverUserId(),
                    appointment.getProposerUserId(), room, key(event.appointmentId(), "proposed"));
        } catch (RuntimeException e) {
            log.error("약속 제안 알림 발행 실패. appointmentId={}", event.appointmentId(), e);
        }
    }

    @TransactionalEventListener
    public void onConfirmed(AppointmentConfirmed event) {
        try {
            Appointment appointment = appointmentRepository.findById(event.appointmentId()).orElse(null);
            if (appointment == null) {
                log.error("확정 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", event.appointmentId());
                return;
            }
            RoomContext room = roomContextOf(event.exchangeId());
            if (room != null) {
                notify(NotificationType.APPOINTMENT_CONFIRMED, appointment.getProposerUserId(),
                        appointment.getReceiverUserId(), room, key(event.appointmentId(), "confirmed"));
                scheduleReminderAndConfirmation(appointment, room);
            }
            // 확정한 상대가 자동 취소된 다른 방 제안자들의 "상대"다
            event.autoRejectedAppointmentIds()
                    .forEach(autoRejectedId -> notifyAutoCanceled(autoRejectedId, appointment.getReceiverUserId()));
        } catch (RuntimeException e) {
            log.error("약속 확정 알림 발행 실패. appointmentId={}", event.appointmentId(), e);
        }
    }

    @TransactionalEventListener
    public void onProposalResolved(AppointmentProposalResolved event) {
        try {
            if (event.resolution() != AppointmentProposalResolution.REJECTED) {
                // 철회는 알림을 만들지 않는다 (AC-3)
                return;
            }
            Appointment appointment = appointmentRepository.findById(event.appointmentId()).orElse(null);
            if (appointment == null) {
                log.error("거절 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", event.appointmentId());
                return;
            }
            RoomContext room = roomContextOf(event.exchangeId());
            if (room == null) {
                return;
            }
            notify(NotificationType.APPOINTMENT_REJECTED, appointment.getProposerUserId(),
                    appointment.getReceiverUserId(), room, key(event.appointmentId(), "rejected"));
        } catch (RuntimeException e) {
            log.error("약속 거절 알림 발행 실패. appointmentId={}", event.appointmentId(), e);
        }
    }

    /**
     * 제안 만료 커밋 뒤 양쪽에 각각 APPOINTMENT_PROPOSAL_EXPIRED를 요청한다. 상대 회원이 sender다 (AC-8, E-10-1, #261)
     */
    @TransactionalEventListener
    public void onProposalExpired(AppointmentProposalExpired event) {
        try {
            Appointment appointment = appointmentRepository.findById(event.appointmentId()).orElse(null);
            if (appointment == null) {
                log.error("제안 만료 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", event.appointmentId());
                return;
            }
            RoomContext room = roomContextOf(event.exchangeId());
            if (room == null) {
                return;
            }
            notify(NotificationType.APPOINTMENT_PROPOSAL_EXPIRED, appointment.getProposerUserId(),
                    appointment.getReceiverUserId(), room, key(event.appointmentId(), "proposal_expired"));
            notify(NotificationType.APPOINTMENT_PROPOSAL_EXPIRED, appointment.getReceiverUserId(),
                    appointment.getProposerUserId(), room, key(event.appointmentId(), "proposal_expired"));
        } catch (RuntimeException e) {
            log.error("약속 제안 만료 알림 발행 실패. appointmentId={}", event.appointmentId(), e);
        }
    }

    @TransactionalEventListener
    public void onCanceled(AppointmentCanceled event) {
        try {
            cancelSchedules(event.appointmentId());
            // 먼저 답한 쪽의 못 만남(NOT_MET)도 실제 약속 취소다(X-공통.md 46행). 교환 완료 뒤 상대가 답이
            // 엇갈려 못 만남으로 답하는 경우만 취소 알림을 보내지 않는데(X-공통.md 76행), 그 경우는
            // RespondConfirmationHandler가 AppointmentCanceled 자체를 발행하지 않으므로(최초 전이에서만
            // 발행) 여기서 source로 따로 걸러낼 필요가 없다. source 종류와 상관없이 모두 처리한다
            Appointment appointment = appointmentRepository.findById(event.appointmentId()).orElse(null);
            if (appointment == null) {
                log.error("취소 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", event.appointmentId());
                return;
            }
            Long cancelerId = cancelerOf(appointment, event.source());
            if (event.source() == AppointmentCancellationSource.POST_CLEANUP) {
                // 게시글 정리 자체가 원인이므로 상대 알림은 POST_DELETED로 단일화하고, 별도 APPOINTMENT_CANCELED는
                // 만들지 않는다 (#245 확정 결정 2)
            } else if (cancelerId == null) {
                log.error("취소자를 확인할 수 없어 취소 알림을 건너뜀. appointmentId={}, source={}",
                        event.appointmentId(), event.source());
            } else {
                notifyCanceledCounterpart(appointment, cancelerId, event.exchangeId(), event.appointmentId());
            }
            notifyReopened(event.relatedPostIds(), event.exchangeId(), event.occurredAt());
        } catch (RuntimeException e) {
            log.error("약속 취소 알림 발행 실패. appointmentId={}", event.appointmentId(), e);
        }
    }

    @TransactionalEventListener
    public void onCanceledByMemberWithdrawal(AppointmentCanceledByMemberWithdrawal event) {
        try {
            cancelSchedules(event.appointmentId());
            Appointment appointment = appointmentRepository.findById(event.appointmentId()).orElse(null);
            if (appointment == null) {
                log.error("탈퇴로 인한 취소 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", event.appointmentId());
                return;
            }
            notifyCanceledCounterpart(appointment, event.withdrawnMemberId(), appointment.getExchangeId(),
                    event.appointmentId());
            // 탈퇴 이벤트는 occurredAt이 없어 같은 유스케이스 기준 시각이 없으므로 리스너의 now를 쓴다 (B-1, #261)
            notifyReopened(event.postIds(), appointment.getExchangeId(), serviceTime.now());
        } catch (RuntimeException e) {
            log.error("탈퇴로 인한 약속 취소 알림 발행 실패. appointmentId={}", event.appointmentId(), e);
        }
    }

    /**
     * 교환이 끝나면(완료) 남은 사전 알림 · 교환 확인 · 리마인드 · 자동 완료 예고 예약을 모두 취소한다. 자동
     * 완료(autoCompleted=true)면 양쪽에 AUTO_COMPLETED를 한 번씩 요청한다. 수동 완료는 #222 범위의 알림
     * 종류가 아니므로 완료 자체의 눈에 보이는 알림은 만들지 않는다 (F-03-1, #249)
     */
    @TransactionalEventListener
    public void onExchangeCompleted(ExchangeCompleted event) {
        try {
            cancelSchedules(event.appointmentId());
            if (event.autoCompleted()) {
                notifyAutoCompleted(event.appointmentId());
            }
        } catch (RuntimeException e) {
            log.error("교환 완료로 인한 예약 취소 실패. appointmentId={}", event.appointmentId(), e);
        }
    }

    /**
     * 자동 완료 커밋 뒤 양쪽에 AUTO_COMPLETED를 한 번씩 요청한다. 상대 회원이 sender다 (AC-8)
     */
    private void notifyAutoCompleted(Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId).orElse(null);
        if (appointment == null) {
            log.error("자동 완료 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", appointmentId);
            return;
        }
        RoomContext room = roomContextOf(appointment.getExchangeId());
        if (room == null) {
            return;
        }
        notify(NotificationType.AUTO_COMPLETED, appointment.getProposerUserId(), appointment.getReceiverUserId(),
                room, key(appointmentId, "auto_completed"));
        notify(NotificationType.AUTO_COMPLETED, appointment.getReceiverUserId(), appointment.getProposerUserId(),
                room, key(appointmentId, "auto_completed"));
    }

    private void notifyCanceledCounterpart(Appointment appointment, Long cancelerId, Long exchangeId,
                                           Long appointmentId) {
        RoomContext room = roomContextOf(exchangeId);
        if (room == null) {
            return;
        }
        Long counterpart = counterpartOf(appointment, cancelerId);
        notify(NotificationType.APPOINTMENT_CANCELED, counterpart, cancelerId, room, key(appointmentId, "canceled"));
    }

    /**
     * 취소 알림의 sender(취소한 사람)를 찾는다. 일반 취소(DIRECT · CHAT_ROOM_LEAVE)는
     * {@code canceledByUserId}가 있지만, 먼저 답한 쪽의 못 만남(NOT_MET)은 {@code Appointment#cancel}을
     * 거치지 않아 그 필드가 비어 있다. 이때는 이 전이를 결정한 최초 NOT_MET 응답자를 확인 응답에서 찾는다
     */
    private Long cancelerOf(Appointment appointment, AppointmentCancellationSource source) {
        if (source != AppointmentCancellationSource.NOT_MET) {
            return appointment.getCanceledByUserId();
        }
        return appointment.getConfirmationReplies().stream()
                .filter(reply -> reply.answer() == ConfirmationAnswer.NOT_MET)
                .map(ConfirmationReply::userId)
                .findFirst()
                .orElse(null);
    }

    /**
     * 같은 글(또는 첨부 글)에 걸려 있던 다른 방의 수락 대기 제안자들에게, 다시 약속을 잡을 수 있게 됐다고 알린다.
     * 방마다 상대(게시자)가 보낸이고, 중복 없이 방 하나당 한 번만 보낸다 (AC-4 "게시자는 중복 없이 1건").
     * 만료된 제안은 재오픈 알림 대상이 아니다 (AC-7, B-1, E-10-1, #261)
     */
    private void notifyReopened(List<Long> relatedPostIds, Long excludedExchangeId, Instant now) {
        List<Appointment> pending = appointmentRepository.findPendingProposalsInvolving(relatedPostIds,
                excludedExchangeId, now);
        for (Appointment proposal : pending) {
            RoomContext room = roomContextOf(proposal.getExchangeId());
            if (room == null) {
                continue;
            }
            notify(NotificationType.APPOINTMENT_REOPENED, proposal.getProposerUserId(),
                    proposal.getReceiverUserId(), room, key(proposal.getId(), "reopened"));
        }
    }

    private void notifyAutoCanceled(Long autoRejectedAppointmentId, Long confirmerId) {
        Appointment other = appointmentRepository.findById(autoRejectedAppointmentId).orElse(null);
        if (other == null) {
            log.error("자동 취소 알림 발행 실패: 약속을 찾을 수 없음. appointmentId={}", autoRejectedAppointmentId);
            return;
        }
        RoomContext room = roomContextOf(other.getExchangeId());
        if (room == null) {
            return;
        }
        notify(NotificationType.APPOINTMENT_PROPOSAL_AUTO_CANCELED, other.getProposerUserId(), confirmerId, room,
                key(autoRejectedAppointmentId, "auto_canceled"));
    }

    /**
     * 확정 때 두 참여자 각각에게 사전 알림(SCHEDULED만, 지난 시각 제외), 교환 확인, +24시간 미응답 리마인드,
     * +48시간 자동 완료 예고를 예약한다 (AC-1, AC-2, AC-6~AC-8, #249)
     */
    private void scheduleReminderAndConfirmation(Appointment appointment, RoomContext room) {
        Instant confirmationOpensAt = appointment.confirmationOpensAt();
        if (confirmationOpensAt != null) {
            scheduleForBoth(NotificationType.EXCHANGE_CONFIRMATION, appointment, room, confirmationOpensAt,
                    AppointmentScheduleKeys.confirmationKey(appointment.getId()), "confirmation");
            scheduleForBoth(NotificationType.EXCHANGE_CONFIRMATION_REMINDER, appointment, room,
                    confirmationOpensAt.plus(Duration.ofDays(1)),
                    AppointmentScheduleKeys.confirmationReminderKey(appointment.getId()), "confirmation_reminder");
            scheduleForBoth(NotificationType.AUTO_COMPLETE_SOON, appointment, room,
                    confirmationOpensAt.plus(Duration.ofDays(2)),
                    AppointmentScheduleKeys.autoCompleteSoonKey(appointment.getId()), "auto_complete_soon");
        }
        if (appointment.getTime().type() == AppointmentTimeType.SCHEDULED) {
            Instant reminderAt = appointment.getTime().scheduledAt().minus(REMINDER_LEAD);
            // 사전 알림 시각이 확정 시각과 같거나 이미 지났으면 예약하지 않는다 (AC-8)
            if (reminderAt.isAfter(appointment.getConfirmedAt())) {
                scheduleForBoth(NotificationType.APPOINTMENT_REMINDER, appointment, room, reminderAt,
                        AppointmentScheduleKeys.reminderKey(appointment.getId()), "reminder");
            }
        }
    }

    /**
     * 받는 사람마다 "상대"가 다르므로(제목이 상대 닉네임) 참여자 두 명에게 따로 예약한다
     */
    private void scheduleForBoth(NotificationType type, Appointment appointment, RoomContext room, Instant fireAt,
                                 String scheduleKey, String keySuffix) {
        scheduleOne(type, appointment.getProposerUserId(), appointment.getReceiverUserId(), room, fireAt,
                scheduleKey, key(appointment.getId(), keySuffix));
        scheduleOne(type, appointment.getReceiverUserId(), appointment.getProposerUserId(), room, fireAt,
                scheduleKey, key(appointment.getId(), keySuffix));
    }

    private void scheduleOne(NotificationType type, Long receiverId, Long senderId, RoomContext room,
                             Instant fireAt, String scheduleKey, String notificationKey) {
        eventPublisher.publishEvent(new NotificationRequested(type, List.of(receiverId), senderId, room.target(),
                room.params(), fireAt, scheduleKey, notificationKey, room.pushEligible(receiverId)));
    }

    private void notify(NotificationType type, Long receiverId, Long senderId, RoomContext room,
                        String notificationKey) {
        eventPublisher.publishEvent(new NotificationRequested(type, List.of(receiverId), senderId, room.target(),
                room.params(), null, null, notificationKey, room.pushEligible(receiverId)));
    }

    /**
     * 네 예약 키(사전 알림, 교환 확인, 24시간 리마인드, 48시간 자동 완료 예고)를 모두 취소한다. 이미 없는 예약
     * 취소도 성공으로 처리된다(AC-9, listener의 기존 삭제 계약). 응답·취소·완료 등 약속이 끝나는 모든 경로가
     * 이 메서드를 거쳐 네 예약을 함께 취소한다 (AC-4, #249)
     */
    private void cancelSchedules(Long appointmentId) {
        eventPublisher.publishEvent(NotificationRequested.cancelSchedule(NotificationType.APPOINTMENT_REMINDER,
                AppointmentScheduleKeys.reminderKey(appointmentId)));
        eventPublisher.publishEvent(NotificationRequested.cancelSchedule(NotificationType.EXCHANGE_CONFIRMATION,
                AppointmentScheduleKeys.confirmationKey(appointmentId)));
        eventPublisher.publishEvent(NotificationRequested.cancelSchedule(NotificationType.EXCHANGE_CONFIRMATION_REMINDER,
                AppointmentScheduleKeys.confirmationReminderKey(appointmentId)));
        eventPublisher.publishEvent(NotificationRequested.cancelSchedule(NotificationType.AUTO_COMPLETE_SOON,
                AppointmentScheduleKeys.autoCompleteSoonKey(appointmentId)));
    }

    private Long counterpartOf(Appointment appointment, Long memberId) {
        return appointment.getProposerUserId().equals(memberId)
                ? appointment.getReceiverUserId()
                : appointment.getProposerUserId();
    }

    private static String key(Long appointmentId, String suffix) {
        return "appointment:" + appointmentId + ":" + suffix;
    }

    /**
     * 실제 채팅방 target과 게시글 제품명, 참여자별 방 알림 설정을 한 번에 조회한다. 채팅방 정보가 없으면
     * 데이터 불일치이므로 조용히 성공으로 처리하지 않고 오류를 남긴다
     */
    private RoomContext roomContextOf(Long exchangeId) {
        Optional<ChatRoomNotificationSetting> setting = chatRoomPort.findNotificationSettingByExchangeId(exchangeId);
        if (setting.isEmpty()) {
            log.error("채팅방 알림 설정을 찾을 수 없어 알림을 건너뜀. exchangeId={}", exchangeId);
            return null;
        }
        Exchange exchange = exchangeRepository.findById(exchangeId).orElse(null);
        if (exchange == null) {
            log.error("교환을 찾을 수 없어 알림을 건너뜀. exchangeId={}", exchangeId);
            return null;
        }
        String productName = postPort.findById(exchange.getPostId()).map(PostInfo::title).orElse(null);
        return new RoomContext(setting.get(), productName);
    }

    private record RoomContext(ChatRoomNotificationSetting setting, String productName) {

        NotificationRequested.Target target() {
            return new NotificationRequested.Target(NotificationTargetType.CHAT_ROOM, setting.chatRoomId());
        }

        Map<String, String> params() {
            return productName == null ? Map.of() : Map.of(PRODUCT_NAME_PARAM, productName);
        }

        List<Long> pushEligible(Long receiverId) {
            return setting.isNotificationEnabledFor(receiverId) ? List.of(receiverId) : List.of();
        }
    }
}
