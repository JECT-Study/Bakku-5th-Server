package com.ject.chat.infrastructure.repository;

import com.ject.chat.application.dto.ChatMessageCardType;
import com.ject.chat.application.dto.ChatMessageSystemCode;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDirection;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * CH-1 목록의 chat BC 로컬 데이터를 PostgreSQL에서 직접 조회한다. 상대 회원·게시글은 조인하지 않고 ID만 둔다
 */
@Repository
@RequiredArgsConstructor
public class JpaChatRoomListReader implements ChatRoomListReader {

    private static final String FIND_PAGE_SQL = """
            SELECT
                cr.id,
                cr.exchange_id,
                cr.post_id,
                cp_counterpart.member_id,
                (cp_counterpart.left_at IS NOT NULL),
                (cp_viewer.role = 'REQUESTER'),
                cp_viewer.notification_enabled,
                lm.id,
                lm.created_at,
                lm.sender_user_id,
                lm.type,
                lm.text_content,
                lm.system_code,
                lm.system_text,
                lm.card_type,
                (SELECT count(*) FROM chat_message um
                 WHERE um.chat_room_id = cr.id
                   AND um.id > coalesce(cp_viewer.last_read_message_id, 0)
                   AND (um.sender_user_id IS NULL OR um.sender_user_id <> :viewerId))
            FROM chat_room cr
            JOIN chat_participant cp_viewer
                ON cp_viewer.chat_room_id = cr.id AND cp_viewer.member_id = :viewerId AND cp_viewer.left_at IS NULL
            JOIN chat_participant cp_counterpart
                ON cp_counterpart.chat_room_id = cr.id AND cp_counterpart.member_id <> :viewerId
            JOIN LATERAL (
                SELECT m.id, m.created_at, m.sender_user_id, m.type, m.text_content, m.system_code, m.system_text,
                       m.card_type
                FROM chat_message m
                WHERE m.chat_room_id = cr.id
                ORDER BY m.created_at DESC, m.id DESC
                LIMIT 1
            ) lm ON true
            WHERE 1 = 1
            """;

    private static final String SUM_UNREAD_SQL = """
            SELECT coalesce(sum(
                (SELECT count(*) FROM chat_message um
                 WHERE um.chat_room_id = cr.id
                   AND um.id > coalesce(cp_viewer.last_read_message_id, 0)
                   AND (um.sender_user_id IS NULL OR um.sender_user_id <> :viewerId))
            ), 0)
            FROM chat_room cr
            JOIN chat_participant cp_viewer
                ON cp_viewer.chat_room_id = cr.id AND cp_viewer.member_id = :viewerId AND cp_viewer.left_at IS NULL
            JOIN chat_participant cp_counterpart
                ON cp_counterpart.chat_room_id = cr.id AND cp_counterpart.member_id <> :viewerId
            WHERE 1 = 1
            """;

    private final EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public List<Row> findPage(Condition condition, ChatRoomCursor cursor, int limit) {
        List<String> filters = new ArrayList<>();
        if (condition.direction() != null) {
            filters.add("cp_viewer.role = :direction");
        }
        if (condition.postId() != null) {
            filters.add("cr.post_id = :postId");
            filters.add("cp_counterpart.role = 'REQUESTER'");
            filters.add("cp_counterpart.left_at is null");
        }
        boolean hasExcluded = hasExcluded(condition.excludedCounterpartIds());
        if (hasExcluded) {
            filters.add("cp_counterpart.member_id not in (:excludedIds)");
        }
        if (cursor != null) {
            filters.add("(lm.created_at < :cursorTime or (lm.created_at = :cursorTime and lm.id < :cursorId))");
        }

        String sql = FIND_PAGE_SQL
                + filters.stream().map(filter -> " AND " + filter + "\n").collect(Collectors.joining())
                + "ORDER BY lm.created_at DESC, lm.id DESC\nLIMIT :limit";

        Query query = entityManager.createNativeQuery(sql)
                .setParameter("viewerId", condition.viewerId())
                .setParameter("limit", limit);
        if (condition.direction() != null) {
            query.setParameter("direction", viewerRoleOf(condition.direction()));
        }
        if (condition.postId() != null) {
            query.setParameter("postId", condition.postId());
        }
        if (hasExcluded) {
            query.setParameter("excludedIds", condition.excludedCounterpartIds());
        }
        if (cursor != null) {
            query.setParameter("cursorTime", Timestamp.from(cursor.lastMessageCreatedAt()));
            query.setParameter("cursorId", cursor.lastMessageId());
        }

        List<Object[]> rows = query.getResultList();
        return rows.stream().map(JpaChatRoomListReader::toRow).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public int sumUnreadCount(Long viewerId, List<Long> excludedCounterpartIds) {
        boolean hasExcluded = hasExcluded(excludedCounterpartIds);
        String sql = SUM_UNREAD_SQL + (hasExcluded ? " AND cp_counterpart.member_id not in (:excludedIds)" : "");

        Query query = entityManager.createNativeQuery(sql).setParameter("viewerId", viewerId);
        if (hasExcluded) {
            query.setParameter("excludedIds", excludedCounterpartIds);
        }
        return ((Number) query.getSingleResult()).intValue();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Row> findByChatRoomId(Long viewerId, Long chatRoomId, List<Long> excludedCounterpartIds) {
        List<String> filters = new ArrayList<>();
        filters.add("cr.id = :chatRoomId");
        boolean hasExcluded = hasExcluded(excludedCounterpartIds);
        if (hasExcluded) {
            filters.add("cp_counterpart.member_id not in (:excludedIds)");
        }

        String sql = FIND_PAGE_SQL
                + filters.stream().map(filter -> " AND " + filter + "\n").collect(Collectors.joining());

        Query query = entityManager.createNativeQuery(sql)
                .setParameter("viewerId", viewerId)
                .setParameter("chatRoomId", chatRoomId);
        if (hasExcluded) {
            query.setParameter("excludedIds", excludedCounterpartIds);
        }

        List<Object[]> rows = query.getResultList();
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        if (rows.size() > 1) {
            throw new IllegalStateException("방 하나에 둘 이상의 목록 행이 조회되었습니다. chatRoomId=" + chatRoomId);
        }
        return Optional.of(toRow(rows.get(0)));
    }

    private static boolean hasExcluded(List<Long> excludedCounterpartIds) {
        return excludedCounterpartIds != null && !excludedCounterpartIds.isEmpty();
    }

    /**
     * RECEIVED(받은 요청)는 조회 회원이 게시자(OWNER), SENT(보낸 요청)는 요청자(REQUESTER)인 방이다
     */
    private static String viewerRoleOf(ChatRoomDirection direction) {
        return switch (direction) {
            case RECEIVED -> ChatParticipantRole.OWNER.name();
            case SENT -> ChatParticipantRole.REQUESTER.name();
        };
    }

    private static Row toRow(Object[] row) {
        return new Row(
                toLong(row[0]),
                toLong(row[1]),
                toLong(row[2]),
                toLong(row[3]),
                (Boolean) row[4],
                (Boolean) row[5],
                toLong(row[7]),
                toInstant(row[8]),
                toLong(row[9]),
                ChatMessageType.valueOf((String) row[10]),
                (String) row[11],
                row[12] == null ? null : ChatMessageSystemCode.valueOf((String) row[12]),
                (String) row[13],
                row[14] == null ? null : ChatMessageCardType.valueOf((String) row[14]),
                ((Number) row[15]).intValue(),
                (Boolean) row[6]
        );
    }

    private static Long toLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    /**
     * Hibernate 버전에 따라 timestamp 컬럼이 {@code Instant} 또는 {@code Timestamp}로 매핑되므로 둘 다 받는다
     */
    private static Instant toInstant(Object value) {
        return switch (value) {
            case null -> null;
            case Instant instant -> instant;
            case Timestamp timestamp -> timestamp.toInstant();
            default -> throw new IllegalStateException("예상하지 못한 시각 타입입니다. type=" + value.getClass());
        };
    }
}
