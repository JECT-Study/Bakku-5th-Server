package com.ject.chat.application.dto;

/**
 * #277 방 상태 변경을 받을 현재 참여자 한 명과 그 회원 기준 CH-2 상태 스냅샷
 *
 * @param memberId 수신 회원 ID
 * @param detail   그 회원 기준 CH-2 채팅방 상세 조회 결과
 */
public record ChatRoomStateDeliveryResult(Long memberId, ChatRoomDetailResult detail) {
}
