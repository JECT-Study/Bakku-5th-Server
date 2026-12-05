package com.ject.exchange.application.port;

import com.ject.exchange.application.dto.dto.ChatRoomInfo;
import com.ject.exchange.application.dto.dto.ChatRoomNotificationSetting;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * 교환 요청 생성 흐름에서 chat BC의 채팅방을 찾거나 만드는 Port
 */
public interface ChatRoomPort {

    /**
     * (postId, requesterId) 조합의 잠금을 먼저 잡고, 그 안에서 기존 연결 상태를 조회하도록 chat BC에 요청한다.
     * 호출한 이 트랜잭션이 끝날 때까지 잠금이 유지된다
     */
    ChatRoomInfo lockAndFind(Long postId, Long requesterId);

    /**
     * 신규 교환 저장 뒤 채팅방과 요청자·게시자 참여자를 만들도록 chat BC에 요청한다
     */
    Long create(Long exchangeId, Long postId, Long requesterId, Long ownerId);

    /**
     * {@link #create}와 같은 일을 하고, 성공하면 게시자에게 {@code EXCHANGE_REQUESTED} 알림도 함께 보낸다
     * (AC-1, #222). CreateExchangeHandler의 생성자를 바꾸면 고정 인자 수로 만들어진 기존 테스트 Fake가 깨지므로,
     * Handler는 새 알림 발행 의존성 없이 이 메서드만 호출한다.
     * <p>
     * 기본 구현은 알림 없이 {@link #create}로 위임한다. 실제 어댑터({@code ChatRoomAdapter})가 재정의해
     * 알림을 함께 보낸다
     *
     * @param productName 알림 문구에 쓸 게시글 제품명, 없으면 null
     */
    default Long createAndNotify(Long exchangeId, Long postId, Long requesterId, Long ownerId, String productName) {
        return create(exchangeId, postId, requesterId, ownerId);
    }

    /**
     * 교환에 연결된 채팅방 ID를 조회한다. 아직 없으면 empty
     */
    Optional<Long> findChatRoomIdByExchangeId(Long exchangeId);

    /**
     * 교환에 연결된 채팅방의 실제 ID와 참여자별 방 알림 설정을 함께 조회한다. 아직 채팅방이 없으면 empty.
     * 알림 발행 시 목록 수신자와 푸시 수신자를 나누는 데 쓴다 (#222)
     * <p>
     * 기본 구현은 항상 empty다. 기존 테스트 Fake까지 함께 고치지 않아도 되도록 default로 두었으니, 실제 어댑터
     * ({@code ChatRoomAdapter})는 반드시 재정의한다.
     */
    default Optional<ChatRoomNotificationSetting> findNotificationSettingByExchangeId(Long exchangeId) {
        return Optional.empty();
    }

    /**
     * 교환 ID 목록으로 연결된 채팅방 링크를 일괄 조회한다. 교환 내역 목록이 N+1 없이 각 항목의 입장 가능 여부를
     * 표시하는 데 쓴다 (#287, G-04-1).
     * <p>
     * 기본 구현은 항상 빈 Map이다. 기존 테스트 Fake까지 함께 고치지 않아도 되도록 default로 두었으니, 실제 어댑터
     * ({@code ChatRoomAdapter})는 반드시 재정의한다.
     *
     * @param exchangeIds 교환 ID 목록 (중복 가능)
     * @param memberId    조회 기준 회원(조회자) ID
     * @return 교환 ID별 채팅방 정보. 방이 없거나 memberId가 참여자가 아닌 교환 ID는 포함하지 않는다
     */
    default Map<Long, ChatRoomInfo> findAllLinksByExchangeIds(Collection<Long> exchangeIds, Long memberId) {
        return Map.of();
    }
}
