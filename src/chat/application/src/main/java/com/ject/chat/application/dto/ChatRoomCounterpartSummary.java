package com.ject.chat.application.dto;

/**
 * CH-1 채팅 목록 행의 상대 요약
 *
 * @param userId   상대 회원 ID
 * @param nickname 상대 닉네임. 탈퇴한 회원이면 user BC 계약의 "탈퇴한 사용자"
 * @param left     상대 참여자가 이 방을 나갔는지
 */
public record ChatRoomCounterpartSummary(Long userId, String nickname, boolean left) {
}
