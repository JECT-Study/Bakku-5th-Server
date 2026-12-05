package com.ject.chat.domain.repository;

import com.ject.chat.domain.domain.chatroom.ChatRoom;

import java.util.Collection;
import java.util.List;
import java.util.Map;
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

    /**
     * 교환 ID 목록으로 연결된 채팅방을 일괄 조회한다. 대상 회원이 participant인 방만 교환 ID 기준으로 묶어
     * 반환한다. 방이 없거나 대상 회원이 participant가 아닌 교환 ID는 결과에 포함하지 않는다 (#287)
     * <p>
     * 기본 구현은 실제 batch 쿼리가 아직 없음을 드러내기 위해 미구현 예외를 던진다. infrastructure Adapter가
     * 실제 쿼리를 구현하면 이 메서드를 오버라이드한다.
     *
     * @throws UnsupportedOperationException 아직 구현되지 않음
     */
    default Map<Long, ChatRoom> findAllByExchangeIdIn(Collection<Long> exchangeIds, Long memberId) {
        throw new UnsupportedOperationException("ChatRoomRepository.findAllByExchangeIdIn은 아직 구현되지 않았습니다 (#287)");
    }
}
