package com.ject.chat.domain.repository;

import com.ject.chat.domain.domain.chatroom.ChatRoom;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ChatRoomRepository {

    ChatRoom save(ChatRoom chatRoom);

    Optional<ChatRoom> findById(Long id);

    /**
     * 행 잠금을 걸고 조회한다. CH-4 전송처럼 같은 방의 동시 Command를 직렬화할 때 먼저 호출한다
     */
    Optional<ChatRoom> findByIdForUpdate(Long id);

    /**
     * 동일 게시글·동일 요청자가 만든 방을 찾는다. 나간 방도 포함한다
     */
    Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId);

    /**
     * 교환 ID로 연결된 채팅방 ID만 조회한다
     */
    Optional<Long> findChatRoomIdByExchangeId(Long exchangeId);

    /**
     * 게시글에서 요청자가 나가지 않은 방의 수를 센다
     */
    int countActiveRequestsByPostId(Long postId);

    /**
     * 완료된 게시글의 다른 채팅방 안내 대상을 조회한다 (CH-7, #183)
     */
    List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds);
}
