package com.ject.chat.application.dto.command;

import com.ject.chat.application.dto.ReadMessagesResult;
import com.ject.common.core.cqrs.command.Command;

/**
 * CH-5 메시지 읽음 처리. 저장된 읽음 위치와 그 기준 안 읽은 수를 반환한다
 *
 * @param memberId          로그인 회원. 요청 body나 stub 상수로 정하지 않는다
 * @param lastReadMessageId 요청 읽음 위치. 현재 저장 위치보다 작으면 무시된다
 */
public record ReadChatMessagesCommand(
        Long chatRoomId,
        Long memberId,
        Long lastReadMessageId
) implements Command<ReadMessagesResult> {
}
