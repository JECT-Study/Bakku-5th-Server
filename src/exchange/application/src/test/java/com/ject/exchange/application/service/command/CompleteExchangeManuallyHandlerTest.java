package com.ject.exchange.application.service.command;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.common.event.exchange.ExchangeCompleted;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.exchange.application.dto.command.CompleteExchangeManuallyCommand;
import com.ject.exchange.application.dto.dto.ChatRoomInfo;
import com.ject.exchange.application.dto.dto.ChatRoomNotificationSetting;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.port.ChatRoomPort;
import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.domain.appointment.AppointmentTimeType;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentItemIds;
import com.ject.exchange.domain.domain.appointment.vo.AppointmentTime;
import com.ject.exchange.domain.domain.appointment.vo.Place;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.domain.exchange.OfferedItem;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
class CompleteExchangeManuallyHandlerTest {

    private static final Long POST_ID = 100L;
    private static final Long OFFERED_POST_ID = 200L;
    private static final Long OWNER_ID = 20L;
    private static final Long REQUESTER_ID = 10L;
    private static final Long EXCHANGE_ID = 1L;
    private static final Instant NOW = Instant.parse("2026-12-03T01:00:00Z");

    private FakeExchangeRepository exchangeRepository;
    private FakeAppointmentRepository appointmentRepository;
    private FakePostLockRepository postLockRepository;
    private FakePostPort postPort;
    private FakeChatRoomPort chatRoomPort;
    private List<Object> events;
    private CompleteExchangeManuallyHandler handler;

    @BeforeEach
    void setUp() {
        exchangeRepository = new FakeExchangeRepository();
        appointmentRepository = new FakeAppointmentRepository(exchangeRepository, NOW.minusSeconds(60));
        postLockRepository = new FakePostLockRepository(appointmentRepository);
        postPort = new FakePostPort();
        chatRoomPort = new FakeChatRoomPort();
        events = new ArrayList<>();
        ApplicationEventPublisher eventPublisher = events::add;
        handler = new CompleteExchangeManuallyHandler(exchangeRepository, appointmentRepository,
                postLockRepository, postPort, chatRoomPort,
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))), eventPublisher);
        exchangeRepository.preload(exchange(EXCHANGE_ID, REQUESTER_ID, ExchangeStatus.ACTIVE));
        postPort.register(new PostInfo(POST_ID, "대상 글", "target.jpg", OWNER_ID, PostInfo.Status.AVAILABLE));
        postPort.register(new PostInfo(OFFERED_POST_ID, "상대 글", "offered.jpg", REQUESTER_ID,
                PostInfo.Status.AVAILABLE));
        chatRoomPort.register(EXCHANGE_ID, OWNER_ID, REQUESTER_ID);
    }

    @Test
    @DisplayName("유효한 후보를 완료하면 대상 글과 교환만 완료하고 완료 이벤트를 한 번씩 발행한다")
    void handle_validCandidate_completesTargetAndPublishesEvents() {
        Long result = handler.handle(command(EXCHANGE_ID));

        assertEquals(EXCHANGE_ID, result);
        assertEquals(ExchangeStatus.COMPLETED,
                exchangeRepository.findById(EXCHANGE_ID).orElseThrow().getStatus());
        assertEquals(List.of(new FakePostPort.DirectCompletionRequest(POST_ID, OWNER_ID)),
                postPort.directCompletionRequests());
        assertTrue(postPort.completeRequests().isEmpty());
        assertEquals(PostInfo.Status.COMPLETED, postPort.statusOf(POST_ID));
        assertEquals(PostInfo.Status.AVAILABLE, postPort.statusOf(OFFERED_POST_ID));
        assertEquals(2, events.size());
        ExchangeCompleted completed = assertInstanceOf(ExchangeCompleted.class, events.get(0));
        assertEquals(EXCHANGE_ID, completed.appointmentId());
        assertEquals(List.of(REQUESTER_ID, OWNER_ID), completed.memberIds());
        assertTrue(completed.autoCompleted());
        ExchangeTimelineCompleted timeline = assertInstanceOf(ExchangeTimelineCompleted.class, events.get(1));
        assertEquals(EXCHANGE_ID, timeline.appointmentId());
        assertEquals(EXCHANGE_ID, timeline.exchangeId());
        assertEquals(List.of(POST_ID), timeline.relatedPostIds());
        assertTrue(timeline.autoCompleted());
    }

    @Test
    @DisplayName("직접 완료가 경쟁 상태로 거부되면 EXCHANGE_005이고 저장·약속 변경·이벤트 발행이 없다")
    void handle_directCompletionRejected_throwsPostNotRequestableWithoutSideEffects() {
        Exchange otherExchange = exchange(2L, 30L, ExchangeStatus.ACTIVE);
        exchangeRepository.preload(otherExchange);
        appointmentRepository.preload(proposedAppointment(50L, otherExchange));
        postPort.rejectStatusChangeOf(POST_ID);

        ExchangeException exception = assertThrows(ExchangeException.class,
                () -> handler.handle(command(EXCHANGE_ID)));

        assertEquals(ExchangeErrorCode.POST_NOT_REQUESTABLE, exception.getErrorCode());
        assertEquals(ExchangeStatus.ACTIVE, exchangeRepository.findById(EXCHANGE_ID).orElseThrow().getStatus());
        assertEquals(AppointmentStatus.PROPOSED, appointmentRepository.findById(50L).orElseThrow().getStatus());
        assertEquals(0, exchangeRepository.saveCount());
        assertEquals(0, appointmentRepository.saveCount());
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("완료 직전 요청자가 채팅방을 나간 후보는 거부한다")
    void handle_requesterLeft_throwsInvalidCandidate() {
        chatRoomPort.register(EXCHANGE_ID, OWNER_ID);

        ExchangeException exception = assertThrows(ExchangeException.class, () -> handler.handle(command(EXCHANGE_ID)));

        assertEquals(ExchangeErrorCode.INVALID_COMPLETION_CANDIDATE, exception.getErrorCode());
        assertTrue(postPort.completeRequests().isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("대상 게시글이 교환 가능 상태가 아니면 완료를 거부한다")
    void handle_postNotAvailable_throwsPostNotRequestable() {
        postPort.register(new PostInfo(POST_ID, "대상 글", "target.jpg", OWNER_ID, PostInfo.Status.RESERVED));

        ExchangeException exception = assertThrows(ExchangeException.class, () -> handler.handle(command(EXCHANGE_ID)));

        assertEquals(ExchangeErrorCode.POST_NOT_REQUESTABLE, exception.getErrorCode());
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("선택한 교환이 대상 게시글의 요청이 아니면 완료를 거부한다")
    void handle_exchangeForOtherPost_throwsInvalidCandidate() {
        exchangeRepository.preload(Exchange.of(3L, 999L, REQUESTER_ID, OWNER_ID, OfferType.POST,
                List.of(OfferedItem.of(30L, OFFERED_POST_ID, null, null, null, 0, List.of())),
                ExchangeStatus.ACTIVE, null, NOW.minusSeconds(30), NOW.minusSeconds(30)));
        chatRoomPort.register(3L, OWNER_ID, REQUESTER_ID);

        ExchangeException exception = assertThrows(ExchangeException.class, () -> handler.handle(command(3L)));

        assertEquals(ExchangeErrorCode.INVALID_COMPLETION_CANDIDATE, exception.getErrorCode());
    }

    @Test
    @DisplayName("같은 게시글의 진행 중 약속 제안은 취소 카드 이벤트만 발행한다")
    void handle_pendingProposal_cancelsWithoutCancellationEvent() {
        Exchange otherExchange = exchange(2L, 30L, ExchangeStatus.ACTIVE);
        exchangeRepository.preload(otherExchange);
        appointmentRepository.preload(proposedAppointment(50L, otherExchange));

        handler.handle(command(EXCHANGE_ID));

        assertEquals(AppointmentStatus.CANCELED,
                appointmentRepository.findById(50L).orElseThrow().getStatus());
        assertEquals(3, events.size());
        assertInstanceOf(AppointmentProposalResolved.class, events.get(0));
        assertTrue(events.stream().noneMatch(event -> event.getClass().getSimpleName().equals("AppointmentCanceled")));
    }

    @Test
    @DisplayName("같은 완료 요청을 반복하면 상태와 이벤트를 중복 반영하지 않는다")
    void handle_sameRequestTwice_isIdempotent() {
        handler.handle(command(EXCHANGE_ID));
        events.clear();

        Long result = handler.handle(command(EXCHANGE_ID));

        assertEquals(EXCHANGE_ID, result);
        assertTrue(events.isEmpty());
        assertEquals(1, postPort.directCompletionRequests().size());
    }

    @Test
    @DisplayName("같은 게시글이 다른 후보로 이미 완료됐으면 완료를 거부한다")
    void handle_otherCandidateAlreadyCompleted_throwsInvalidCandidate() {
        exchangeRepository.preload(exchange(2L, 30L, ExchangeStatus.COMPLETED));

        ExchangeException exception = assertThrows(ExchangeException.class, () -> handler.handle(command(EXCHANGE_ID)));

        assertEquals(ExchangeErrorCode.INVALID_COMPLETION_CANDIDATE, exception.getErrorCode());
        assertTrue(events.isEmpty());
    }

    private static CompleteExchangeManuallyCommand command(Long exchangeId) {
        return new CompleteExchangeManuallyCommand(POST_ID, exchangeId, OWNER_ID);
    }

    private static Exchange exchange(Long id, Long requesterId, ExchangeStatus status) {
        return Exchange.of(id, POST_ID, requesterId, OWNER_ID, OfferType.POST,
                List.of(OfferedItem.of(id * 10, OFFERED_POST_ID, null, null, null, 0, List.of())),
                status, status == ExchangeStatus.COMPLETED ? NOW.minusSeconds(10) : null,
                NOW.minusSeconds(120 - id), NOW.minusSeconds(120 - id));
    }

    private static Appointment proposedAppointment(Long id, Exchange exchange) {
        return Appointment.of(id, exchange.getId(), exchange.getRequestUserId(), exchange.getOwnerId(),
                AppointmentStatus.PROPOSED, new AppointmentTime(AppointmentTimeType.NOW, null),
                new Place("장소", "주소", 37.0, 127.0),
                new AppointmentItemIds(List.of(exchange.getOfferedItems().get(0).getId())), null,
                null, null, null, NOW.minusSeconds(60), NOW.minusSeconds(60));
    }

    private static final class FakeChatRoomPort implements ChatRoomPort {
        private final Map<Long, ChatRoomNotificationSetting> settings = new HashMap<>();

        void register(Long exchangeId, Long... memberIds) {
            settings.put(exchangeId, new ChatRoomNotificationSetting(exchangeId + 500,
                    java.util.Arrays.stream(memberIds)
                            .map(id -> new ChatRoomNotificationSetting.ParticipantNotificationSetting(id, false))
                            .toList()));
        }

        @Override
        public ChatRoomInfo lockAndFind(Long postId, Long requesterId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Long create(Long exchangeId, Long postId, Long requesterId, Long ownerId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) {
            return settings.containsKey(exchangeId) ? Optional.of(exchangeId + 500) : Optional.empty();
        }

        @Override
        public Optional<ChatRoomNotificationSetting> findNotificationSettingByExchangeId(Long exchangeId) {
            return Optional.ofNullable(settings.get(exchangeId));
        }
    }
}
