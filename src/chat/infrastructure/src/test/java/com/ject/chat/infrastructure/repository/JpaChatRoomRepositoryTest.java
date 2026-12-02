package com.ject.chat.infrastructure.repository;

import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.infrastructure.ChatPostgresTest;
import com.ject.common.jpa.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Instant;
import java.util.List;
@Import({JpaChatRoomRepository.class, JpaAuditingConfig.class})
class JpaChatRoomRepositoryTest extends ChatPostgresTest {

    @Autowired
    private JpaChatRoomRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("채팅방과 요청자·게시자 참여자를 함께 저장하고 복원한다")
    void save_roundTripsRoomAndParticipants() {
        ChatRoom saved = repository.save(ChatRoom.create(1L, 10L, 100L, 200L));
        entityManager.flush();
        entityManager.clear();

        ChatRoom restored = repository.findById(saved.getId()).orElseThrow();

        assertEquals(1L, restored.getExchangeId());
        assertEquals(10L, restored.getPostId());
        assertEquals(100L, restored.getRequesterId());
        assertEquals(2, restored.getParticipants().size());
        assertTrue(restored.isActiveForRequester());
        assertTrue(restored.getParticipants().stream().allMatch(participant -> participant.isNotificationEnabled()
                && participant.getLastReadMessageId() == null));
    }

    @Test
    @DisplayName("같은 게시글과 요청자의 두 번째 채팅방은 DB 유일 제약이 거부한다")
    void save_duplicatePostAndRequester_violatesUniqueConstraint() {
        repository.save(ChatRoom.create(1L, 10L, 100L, 200L));
        entityManager.flush();

        assertThrows(DataIntegrityViolationException.class, () -> {
            repository.save(ChatRoom.create(2L, 10L, 100L, 201L));
            entityManager.flush();
        });
    }

    @Test
    @DisplayName("참여자 한 명의 방 알림 변경을 저장하고 다른 참여자 상태를 보존한다")
    void save_updatedParticipantNotification_roundTripsOnlyTargetState() {
        ChatRoom saved = repository.save(ChatRoom.create(3L, 30L, 300L, 400L));
        ChatRoom updated = saved.withParticipantNotification(300L, false);

        repository.save(updated);
        entityManager.flush();
        entityManager.clear();

        ChatRoom restored = repository.findById(saved.getId()).orElseThrow();
        assertFalse(restored.currentParticipantOf(300L).isNotificationEnabled());
        assertTrue(restored.currentParticipantOf(400L).isNotificationEnabled());
        assertNull(restored.currentParticipantOf(300L).getLastReadMessageId());
        assertNull(restored.currentParticipantOf(400L).getLastReadMessageId());
    }

    @Test
    @Tag("183-chatroom-exit-exchange")
    @Tag("AC:183-chatroom-exit-exchange:AC-2")
    @DisplayName("퇴장한 참여자의 시각·알림·읽음 상태를 영속화하고 상대 상태를 보존한다")
    void save_leftParticipant_roundTripsPersonalState() {
        Instant leftAt = Instant.parse("2026-11-29T06:00:00Z");
        ChatRoom saved = repository.save(ChatRoom.create(4L, 40L, 500L, 600L));
        ChatRoom left = saved.leaveParticipant(500L, leftAt);

        repository.save(left);
        entityManager.flush();
        entityManager.clear();

        ChatRoom restored = repository.findById(saved.getId()).orElseThrow();
        assertEquals(leftAt, restored.participantHistoryOf(500L).getLeftAt());
        assertFalse(restored.participantHistoryOf(500L).isNotificationEnabled());
        assertFalse(restored.participantHistoryOf(600L).hasLeft());
        assertTrue(restored.participantHistoryOf(600L).isNotificationEnabled());
    }

    @Test
    @Tag("183-chatroom-exit-exchange")
    @Tag("AC:183-chatroom-exit-exchange:AC-8")
    @DisplayName("여러 게시글 ID에 연결된 채팅방을 모두 조회한다")
    void findAllByPostIdIn_returnsRoomsAcrossPosts() {
        ChatRoom first = repository.save(ChatRoom.create(5L, 50L, 700L, 800L));
        ChatRoom second = repository.save(ChatRoom.create(6L, 60L, 701L, 801L));
        repository.save(ChatRoom.create(7L, 70L, 702L, 802L));
        entityManager.flush();
        entityManager.clear();

        List<Long> roomIds = repository.findAllByPostIdIn(List.of(60L, 50L)).stream()
                .map(ChatRoom::getId)
                .sorted()
                .toList();

        assertEquals(List.of(first.getId(), second.getId()).stream().sorted().toList(), roomIds);
    }
}
