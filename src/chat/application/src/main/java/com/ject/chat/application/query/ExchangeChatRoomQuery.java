package com.ject.chat.application.query;

import com.ject.chat.application.dto.ChatRoomLink;
import com.ject.chat.application.dto.ChatRoomNotificationInfo;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * 다른 BC가 교환 ID로 연결된 채팅방 ID 또는 참여자별 방 알림 설정을 조회하는 application 공개 계약. 각 BC는 자기
 * application에 Port를 두고, infrastructure Adapter에서 이 인터페이스를 호출한다.
 */
public interface ExchangeChatRoomQuery {

    /**
     * 교환에 연결된 채팅방 ID를 조회한다. 아직 없으면 empty
     *
     * @param exchangeId 교환 ID. null이 아님을 전제한다
     * @return 채팅방 ID. 없으면 empty
     */
    Optional<Long> findChatRoomIdByExchangeId(Long exchangeId);

    /**
     * 교환에 연결된 채팅방의 실제 ID와 참여자별 방 알림 설정을 함께 조회한다. 아직 채팅방이 없으면 empty (#222)
     *
     * @param exchangeId 교환 ID. null이 아님을 전제한다
     */
    Optional<ChatRoomNotificationInfo> findNotificationInfoByExchangeId(Long exchangeId);

    /**
     * 교환 ID 목록으로 연결된 채팅방 링크를 일괄 조회한다. 교환 목록 화면이 N+1 없이 방 상태를 표시하는 데 쓴다 (#287)
     *
     * @param exchangeIds 교환 ID 목록. null이 아님을 전제한다
     * @param memberId    조회 기준 회원(요청자) ID. null이 아님을 전제한다
     * @return 교환 ID별 채팅방 링크. 방이 없거나 memberId가 participant가 아닌 교환 ID는 Map에 포함하지 않는다
     */
    Map<Long, ChatRoomLink> findChatRoomLinksByExchangeIds(Collection<Long> exchangeIds, Long memberId);
}
