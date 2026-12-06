package com.ject.chat.application.dto.query;

import com.ject.chat.application.dto.ChatMessagePage;
import com.ject.common.core.cqrs.query.Query;

/**
 * 신고 채팅방 메시지 운영 조회. 참여자 검사 없이 room 존재만 확인하는 최신순 cursor 조회다
 *
 * @param cursorMessageId 이전 페이지의 마지막 메시지 id. 첫 페이지면 null
 * @param size            한 페이지 크기 (1~100)
 */
public record GetOpsChatMessagesQuery(
        Long chatRoomId,
        Long cursorMessageId,
        Integer size
) implements Query<ChatMessagePage> {

    private static final int MIN_SIZE = 1;
    private static final int MAX_SIZE = 100;

    // API가 이미 거르는 입력(size 범위, cursor 형식)도 application 경계에서 다시 방어한다.
    // 이 경계를 넘는 입력은 호출 코드의 프로그래밍 오류로 보고 IllegalArgumentException으로 거부한다
    public GetOpsChatMessagesQuery {
        if (chatRoomId == null) {
            throw new IllegalArgumentException("채팅방 ID가 필요합니다.");
        }
        if (size == null || size < MIN_SIZE || size > MAX_SIZE) {
            throw new IllegalArgumentException("size는 " + MIN_SIZE + "~" + MAX_SIZE + " 사이여야 합니다.");
        }
        if (cursorMessageId != null && cursorMessageId <= 0) {
            throw new IllegalArgumentException("cursor는 양수여야 합니다.");
        }
    }
}
