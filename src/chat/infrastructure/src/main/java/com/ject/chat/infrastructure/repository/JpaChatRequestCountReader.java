package com.ject.chat.infrastructure.repository;

import com.ject.chat.application.port.ChatRequestCountReader;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * 게시글별 활성 채팅 요청 수 집계를 PostgreSQL에서 단일 쿼리로 조회한다 (#253).
 */
@Repository
@RequiredArgsConstructor
public class JpaChatRequestCountReader implements ChatRequestCountReader {

    private static final String COUNT_ACTIVE_REQUESTS_JPQL = """
            select p.chatRoom.postId, count(p)
            from ChatParticipantEntity p
            where p.chatRoom.postId in :postIds
              and p.role = :role
              and p.leftAt is null
            group by p.chatRoom.postId
            """;

    private final EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public List<Row> countActiveRequestsByPostIds(Collection<Long> postIds) {
        Query query = entityManager.createQuery(COUNT_ACTIVE_REQUESTS_JPQL)
                .setParameter("postIds", postIds)
                .setParameter("role", ChatParticipantRole.REQUESTER);
        List<Object[]> rows = query.getResultList();
        return rows.stream().map(JpaChatRequestCountReader::toRow).toList();
    }

    private static Row toRow(Object[] row) {
        return new Row((Long) row[0], toLong(row[1]));
    }

    /**
     * JPQL {@code count(p)}는 보통 {@code Long}을 반환하지만, Hibernate 버전에 따라 다른 {@code Number}
     * 구현체일 수 있어 안전하게 변환한다
     */
    private static long toLong(Object value) {
        return switch (value) {
            case Long longValue -> longValue;
            case Number number -> number.longValue();
            default -> throw new IllegalStateException(
                    "집계 수의 타입이 예상과 다릅니다. type=" + (value == null ? "null" : value.getClass()));
        };
    }
}
