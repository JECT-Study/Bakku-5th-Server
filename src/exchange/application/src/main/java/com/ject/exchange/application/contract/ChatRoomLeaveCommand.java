package com.ject.exchange.application.contract;

/**
 * chat BC가 참여자 퇴장 시 호출하는 약속·교환 재판정 명령 계약. 각 BC는 자기 application에 Port를 두고,
 * infrastructure Adapter에서 이 인터페이스를 호출한다. 구현은 실제 처리 시점의 최신 상태를 잠금 아래 다시 판정한다
 */
public interface ChatRoomLeaveCommand {

    /**
     * 나가기 시점의 최신 약속·교환 상태를 잠금 아래 재판정하고 필요한 동기 변경(약속 취소 · 자동 완료)을 적용한다
     *
     * @param exchangeId      처리할 교환 ID. null이 아님을 전제한다
     * @param leavingMemberId 나가는 회원 ID
     */
    ChatRoomLeaveResult leave(Long exchangeId, Long leavingMemberId);
}
