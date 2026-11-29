package com.ject.chat.infrastructure.jpa;

import com.ject.chat.infrastructure.entity.ChatMessageEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatMessageEntityRepository extends JpaRepository<ChatMessageEntity, Long> {

    /**
     * 과거 조회. before보다 작은 메시지를 id 내림차순으로 limit개. cursor가 없으면 before = Long.MAX_VALUE
     */
    @Query("select m from ChatMessageEntity m where m.chatRoomId = :chatRoomId and m.id < :before order by m.id desc")
    List<ChatMessageEntity> findRecent(@Param("chatRoomId") Long chatRoomId, @Param("before") Long before,
                                       Limit limit);

    /**
     * 연결 복구 조회. after보다 큰 메시지를 id 오름차순 전체
     */
    List<ChatMessageEntity> findByChatRoomIdAndIdGreaterThanOrderByIdAsc(Long chatRoomId, Long after);

    boolean existsByIdAndChatRoomId(Long id, Long chatRoomId);

    /**
     * 멱등 key(발신자 · clientMessageId) 조합으로 기존 메시지를 찾는다 (CH-4 멱등 판정)
     */
    Optional<ChatMessageEntity> findBySenderUserIdAndClientMessageId(Long senderUserId, String clientMessageId);

    /**
     * CH-5 안 읽은 수 집계. lastReadMessageId보다 id가 크고, memberId가 보내지 않은 해당 방 메시지 수를 센다
     */
    @Query("select count(m) from ChatMessageEntity m where m.chatRoomId = :chatRoomId and m.id > :lastReadMessageId "
            + "and (m.senderUserId is null or m.senderUserId <> :memberId)")
    long countUnreadMessages(@Param("chatRoomId") Long chatRoomId, @Param("memberId") Long memberId,
                              @Param("lastReadMessageId") Long lastReadMessageId);
}
