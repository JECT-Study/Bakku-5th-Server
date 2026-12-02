package com.ject.notification.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.notification.application.service.NotificationCleanupService;
import com.ject.notification.domain.domain.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationCleanupServiceTest {

    private static final Long MEMBER_ID = 101L;
    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    private FakeNotificationRepository notificationRepository;
    private NotificationCleanupService cleanupService;

    @BeforeEach
    void setUp() {
        notificationRepository = new FakeNotificationRepository();
        cleanupService = new NotificationCleanupService(notificationRepository,
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
    }

    @Test
    @DisplayName("보관 기간이 지난 알림만 지우고 지운 수를 돌려준다")
    void deleteExpired() {
        // given
        Instant retentionFrom = Notification.visibleFrom(NOW);
        add(1L, retentionFrom.minusSeconds(1));
        add(2L, retentionFrom.minusSeconds(86400));
        add(3L, retentionFrom);
        add(4L, NOW);

        // when
        long deleted = cleanupService.deleteExpired();

        // then
        assertEquals(2, deleted);
        assertEquals(List.of(3L, 4L), notificationRepository.findAll().stream().map(Notification::getId).toList());
    }

    @Test
    @DisplayName("지울 알림이 없으면 0을 돌려준다")
    void deleteExpired_nothingToDelete() {
        // given
        add(1L, NOW);

        // when & then
        assertEquals(0, cleanupService.deleteExpired());
        assertEquals(1, notificationRepository.findAll().size());
    }

    @Test
    @DisplayName("한 번에 BATCH_SIZE개까지만 지운다")
    void deleteExpired_batchSize() {
        // given
        Instant expired = Notification.visibleFrom(NOW).minusSeconds(1);
        for (long id = 1; id <= NotificationCleanupService.BATCH_SIZE + 1; id++) {
            add(id, expired);
        }

        // when
        long deleted = cleanupService.deleteExpired();

        // then
        assertEquals(NotificationCleanupService.BATCH_SIZE, deleted);
        assertEquals(1, notificationRepository.findAll().size());
    }

    @Test
    @DisplayName("나간 채팅방 알림만 지우고 지운 수를 돌려준다")
    void deleteChatRoomNotifications() {
        // given
        addChatRoomNotification(1L, MEMBER_ID, 5L);
        addChatRoomNotification(2L, MEMBER_ID, 5L);
        addChatRoomNotification(3L, MEMBER_ID, 6L);

        // when
        long deleted = cleanupService.deleteChatRoomNotifications(MEMBER_ID, 5L);

        // then
        assertEquals(2, deleted);
        assertEquals(List.of(3L), notificationRepository.findAll().stream().map(Notification::getId).toList());
    }

    @Test
    @DisplayName("같은 방에 남은 사람의 알림은 지우지 않는다")
    void deleteChatRoomNotifications_keepsCounterpart() {
        // given
        addChatRoomNotification(1L, MEMBER_ID, 5L);
        addChatRoomNotification(2L, 202L, 5L);

        // when
        long deleted = cleanupService.deleteChatRoomNotifications(MEMBER_ID, 5L);

        // then
        assertEquals(1, deleted);
        assertEquals(List.of(2L), notificationRepository.findAll().stream().map(Notification::getId).toList());
    }

    @Test
    @DisplayName("지울 알림이 없으면 0을 돌려준다")
    void deleteChatRoomNotifications_nothingToDelete() {
        // given
        addChatRoomNotification(1L, MEMBER_ID, 5L);

        // when & then
        assertEquals(0, cleanupService.deleteChatRoomNotifications(MEMBER_ID, 6L));
        assertEquals(1, notificationRepository.findAll().size());
    }

    private void addChatRoomNotification(Long id, Long receiverId, Long chatRoomId) {
        notificationRepository.add(Notification.restore(id, receiverId, NotificationType.CHAT_MESSAGE,
                "하치와레러버", "메시지가 왔어요", NotificationTargetType.CHAT_ROOM, chatRoomId, null, NOW));
    }

    private void add(Long id, Instant createdAt) {
        notificationRepository.add(Notification.restore(id, MEMBER_ID, NotificationType.EXCHANGE_REQUESTED,
                "하치와레러버", "[포켓몬 카드] 교환 요청이 왔어요", NotificationTargetType.CHAT_ROOM, 5L, null, createdAt));
    }
}
