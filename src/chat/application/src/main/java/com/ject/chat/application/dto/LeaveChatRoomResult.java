package com.ject.chat.application.dto;

/**
 * CH-7 나가기 결과. 후속 CH-7이 이 값으로 기존 LeaveChatRoomResponse를 조립한다
 *
 * @param chatRoomId          나간 채팅방 ID
 * @param appointmentCanceled 질문 전 확정 약속을 취소했는지. 그 외(약속 없음 · 자동 완료형 · 이미 종료)는 false
 * @param penaltyApplied      매너 점수 감점 적용 여부. 현재 출시 범위에서는 항상 false
 */
public record LeaveChatRoomResult(
        Long chatRoomId,
        boolean appointmentCanceled,
        boolean penaltyApplied
) {
}
