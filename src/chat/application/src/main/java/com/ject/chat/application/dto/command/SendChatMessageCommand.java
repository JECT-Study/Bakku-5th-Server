package com.ject.chat.application.dto.command;

import com.ject.chat.application.dto.ChatMessageSendType;
import com.ject.chat.application.dto.ChatPlace;
import com.ject.common.core.cqrs.command.Command;

import java.util.List;

/**
 * CH-4 메시지 전송. 저장된 메시지 ID(신규 전송) 또는 멱등 재요청의 기존 메시지 ID를 반환한다
 *
 * @param senderUserId    로그인 회원. 요청 body나 stub 상수로 정하지 않는다
 * @param clientMessageId FE가 만든 UUID v7
 * @param text            TEXT일 때만 사용
 * @param imageKeys       IMAGE일 때만 사용. 업로더가 올린 CHAT 임시 key
 * @param place           PLACE일 때만 사용. 보낼 장소
 */
public record SendChatMessageCommand(
        Long chatRoomId,
        Long senderUserId,
        String clientMessageId,
        ChatMessageSendType type,
        String text,
        List<String> imageKeys,
        ChatPlace place
) implements Command<Long> {
}
