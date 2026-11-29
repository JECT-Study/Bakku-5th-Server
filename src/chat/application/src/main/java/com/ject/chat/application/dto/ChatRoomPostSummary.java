package com.ject.chat.application.dto;

/**
 * CH-1 채팅 목록 행의 게시글 요약
 *
 * @param postId       게시글 ID
 * @param thumbnailKey 대표 이미지 key. api에서 URL로 변환한다. 없으면 null
 * @param status       게시글 상태
 */
public record ChatRoomPostSummary(Long postId, String thumbnailKey, ChatPostStatus status) {
}
