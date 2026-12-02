package com.ject.notification.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.chat.ChatRoomLeft;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.notification.application.event.ChatRoomLeftListener;
import com.ject.notification.application.service.NotificationCleanupService;
import com.ject.notification.domain.domain.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatRoomLeftListenerTest {

    private static final Long MEMBER_ID = 101L;
    private static final Long CHAT_ROOM_ID = 5L;
    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    private FakeNotificationRepository notificationRepository;
    private ChatRoomLeftListener listener;

    @BeforeEach
    void setUp() {
        notificationRepository = new FakeNotificationRepository();
        listener = new ChatRoomLeftListener(new NotificationCleanupService(notificationRepository, serviceTime()));
    }

    @Test
    @DisplayName("채팅방을 나가면 나간 사람의 그 방 알림을 지운다")
    void handle() {
        // given
        add(1L, MEMBER_ID, CHAT_ROOM_ID);
        add(2L, MEMBER_ID, 6L);
        add(3L, 202L, CHAT_ROOM_ID);

        // when
        listener.handle(new ChatRoomLeft(CHAT_ROOM_ID, MEMBER_ID, NOW));

        // then
        assertEquals(List.of(2L, 3L), notificationRepository.findAll().stream().map(Notification::getId).toList());
    }

    @Test
    @DisplayName("지울 알림이 없어도 아무 일도 일어나지 않는다")
    void handle_nothingToDelete() {
        // when
        listener.handle(new ChatRoomLeft(CHAT_ROOM_ID, MEMBER_ID, NOW));

        // then
        assertTrue(notificationRepository.findAll().isEmpty());
    }

    @Test
    @DisplayName("알림 삭제가 실패해도 나가기에 예외를 넘기지 않는다")
    void handle_deleteFailed() {
        // given
        ChatRoomLeftListener failing = new ChatRoomLeftListener(
                new NotificationCleanupService(notificationRepository, serviceTime()) {
                    @Override
                    public long deleteChatRoomNotifications(Long memberId, Long chatRoomId) {
                        throw new IllegalStateException("삭제 실패");
                    }
                });

        // when & then
        assertDoesNotThrow(() -> failing.handle(new ChatRoomLeft(CHAT_ROOM_ID, MEMBER_ID, NOW)));
    }

    private ServiceTime serviceTime() {
        return new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
    }

    private void add(Long id, Long receiverId, Long chatRoomId) {
        notificationRepository.add(Notification.restore(id, receiverId, NotificationType.CHAT_MESSAGE,
                "하치와레러버", "메시지가 왔어요", NotificationTargetType.CHAT_ROOM, chatRoomId, null, NOW));
    }
}
