package com.ject.notification.infrastructure.persistence.repository;

import com.ject.common.event.notification.NotificationTargetType;
import com.ject.notification.infrastructure.persistence.entity.NotificationJpaEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, Long> {

    /**
     * (receiver_id, id) 인덱스로 id 커서 조회 (결정 C6).
     */
    @Query("""
            SELECT n FROM NotificationJpaEntity n
            WHERE n.receiverId = :receiverId AND n.id < :cursorId AND n.createdAt >= :createdFrom
            ORDER BY n.id DESC
            """)
    List<NotificationJpaEntity> findPage(@Param("receiverId") Long receiverId, @Param("cursorId") Long cursorId,
                                         @Param("createdFrom") Instant createdFrom, Limit limit);

    /**
     * 안 읽은 알림 부분 인덱스(read_at IS NULL)로 센다 (결정 C6).
     */
    @Query("""
            SELECT COUNT(n) FROM NotificationJpaEntity n
            WHERE n.receiverId = :receiverId AND n.readAt IS NULL AND n.createdAt >= :createdFrom
            """)
    long countUnread(@Param("receiverId") Long receiverId, @Param("createdFrom") Instant createdFrom);

    /**
     * 안 읽은 알림만 바꿔서 동시에 눌러도 읽은 시각이 한 번만 정해진다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE NotificationJpaEntity n SET n.readAt = :readAt, n.updatedAt = :readAt
            WHERE n.id = :id AND n.receiverId = :receiverId AND n.readAt IS NULL AND n.createdAt >= :createdFrom
            """)
    int markRead(@Param("id") Long id, @Param("receiverId") Long receiverId, @Param("readAt") Instant readAt,
                 @Param("createdFrom") Instant createdFrom);

    boolean existsByIdAndReceiverIdAndCreatedAtGreaterThanEqual(Long id, Long receiverId, Instant createdFrom);

    /**
     * 같은 멱등 키 · 받는 사람이 이미 있으면 아무 것도 하지 않는다. notification_key가 null이면 unique 제약에
     * 걸리지 않아 항상 저장된다. 경쟁하는 다른 트랜잭션이 먼저 저장해도 예외 없이 DB가 걸러 준다 (#222)
     *
     * @return 이번에 새로 저장됐으면 1, 이미 있어 건너뛰었으면 0
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            INSERT INTO notification_history (receiver_id, type, title, body, target_type, target_id,
                                               notification_key, created_at, updated_at)
            VALUES (:receiverId, :type, :title, :body, CAST(:targetType AS VARCHAR), CAST(:targetId AS BIGINT),
                    CAST(:notificationKey AS VARCHAR), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (notification_key, receiver_id) DO NOTHING
            """)
    int insertIfAbsent(@Param("receiverId") Long receiverId, @Param("type") String type,
                       @Param("title") String title, @Param("body") String body,
                       @Param("targetType") String targetType, @Param("targetId") Long targetId,
                       @Param("notificationKey") String notificationKey);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE NotificationJpaEntity n SET n.readAt = :readAt, n.updatedAt = :readAt
            WHERE n.receiverId = :receiverId AND n.readAt IS NULL AND n.createdAt >= :createdFrom
            """)
    int markAllRead(@Param("receiverId") Long receiverId, @Param("readAt") Instant readAt,
                    @Param("createdFrom") Instant createdFrom);

    /**
     * 지울 id를 먼저 뽑아 한 번에 잠그는 행 수를 제한한다. JPQL은 LIMIT을 쓸 수 없어 네이티브 쿼리로 둔다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM notification_history WHERE id IN "
            + "(SELECT id FROM notification_history WHERE created_at < :createdBefore ORDER BY id LIMIT :limit)",
            nativeQuery = true)
    int deleteOlderThan(@Param("createdBefore") Instant createdBefore, @Param("limit") int limit);

    /**
     * 받은 사람의 알림 중 이동 대상이 같은 알림을 지운다. (receiver_id, id) 인덱스로 한 사람의 알림만 훑는다.
     * 한 사람이 보관 기간 안에 받는 알림 수가 많지 않아 나눠 지우지 않는다 (X-01-1).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM NotificationJpaEntity n
            WHERE n.receiverId = :receiverId AND n.targetType = :targetType AND n.targetId = :targetId
            """)
    int deleteByTarget(@Param("receiverId") Long receiverId,
                       @Param("targetType") NotificationTargetType targetType, @Param("targetId") Long targetId);
}
