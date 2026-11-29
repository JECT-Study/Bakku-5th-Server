package com.ject.chat.application.dto;

/**
 * chat BC가 필요로 하는 게시글 요약. post BC {@code PostBrief} 계약을 이 형태로 변환한다
 *
 * @param id           게시글 ID
 * @param authorId     작성자 ID. 게시글별 목록 권한(CHAT_015) 판정에 쓴다
 * @param status       게시글 상태
 * @param title        게시글 제목
 * @param thumbnailKey 대표 이미지 key. 없으면 null
 */
public record ChatPostInfo(Long id, Long authorId, ChatPostStatus status, String title, String thumbnailKey) {
}
