package com.ject.chat.domain.repository;

import com.ject.chat.domain.domain.message.CardType;
import com.ject.chat.domain.domain.message.ChatMessage;

import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository {

    /**
     * (senderUserId, clientMessageId) 조합을 다른 트랜잭션이 먼저 저장했으면 구현체가 유일성 제약 위반을
     * 그 경합 신호가 되는 예외로 알린다
     */
    ChatMessage save(ChatMessage chatMessage);

    /**
     * 메시지 ID로 단건 조회한다
     */
    Optional<ChatMessage> findById(Long id);

    /**
     * 멱등 key(발신자 · clientMessageId) 조합으로 기존 메시지를 찾는다 (CH-4 멱등 판정)
     */
    Optional<ChatMessage> findBySenderUserIdAndClientMessageId(Long senderUserId, String clientMessageId);

    /**
     * 과거 조회. beforeMessageId보다 작은 메시지를 id 내림차순으로 limit개 조회한다. beforeMessageId가 없으면 처음부터
     */
    List<ChatMessage> findRecent(Long chatRoomId, Long beforeMessageId, int limit);

    /**
     * 연결 복구 조회. afterMessageId보다 큰 메시지를 id 오름차순 전체 조회한다
     */
    List<ChatMessage> findAfter(Long chatRoomId, Long afterMessageId);

    /**
     * cursor·after 기준 메시지가 이 채팅방에 속하는지 확인한다
     */
    boolean existsByIdAndChatRoomId(Long messageId, Long chatRoomId);

    /**
     * CH-5 안 읽은 수 집계. lastReadMessageId보다 id가 크고, memberId가 보내지 않은 해당 방 메시지 수를 센다
     */
    int countUnreadMessages(Long chatRoomId, Long memberId, Long lastReadMessageId);

    /**
     * server event key로 기존 저장·갱신 결과를 찾는다 (재처리 멱등 판정, #204)
     */
    Optional<ChatMessage> findByServerEventKey(String serverEventKey);

    /**
     * 카드 자연키(chatRoomId, cardType, targetId)로 기존 CARD를 찾는다 (#204)
     */
    Optional<ChatMessage> findCard(Long chatRoomId, CardType cardType, Long targetId);
}
