package com.ject.chat.api.controller;

import com.ject.chat.api.controller.api.ChatMessageApi;
import com.ject.chat.api.dto.request.SendMessageRequest;
import com.ject.chat.api.dto.response.CursorPageResponse;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.chat.api.exception.CursorAfterConflictException;
import com.ject.chat.application.dto.ChatMessagePage;
import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.chat.application.dto.query.GetChatMessageQuery;
import com.ject.chat.application.dto.query.GetChatMessagesQuery;
import com.ject.common.core.cqrs.command.CommandBus;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.image.ImageUrlResolver;
import com.ject.common.web.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ChatMessageController implements ChatMessageApi {

    private final QueryBus queryBus;
    private final CommandBus commandBus;
    private final ImageUrlResolver imageUrlResolver;

    @Override
    public ApiResponse<CursorPageResponse<MessageResponse>> getMessages(Long memberId, Long chatRoomId, String cursor,
                                                                        Integer size, Long after) {
        if (cursor != null && after != null) {
            throw new CursorAfterConflictException();
        }
        GetChatMessagesQuery query = GetChatMessagesQuery.builder()
                .chatRoomId(chatRoomId)
                .viewerId(memberId)
                .cursorMessageId(ChatMessageCursor.decode(cursor))
                .size(size)
                .afterMessageId(after)
                .build();
        ChatMessagePage page = queryBus.send(query);
        List<MessageResponse> messages = page.content().stream()
                .map(result -> MessageResponse.from(result, imageUrlResolver)).toList();
        return ApiResponse.success(new CursorPageResponse<>(messages,
                ChatMessageCursor.encode(page.nextCursorMessageId()), page.hasNext()));
    }

    @Override
    public ApiResponse<MessageResponse> sendMessage(Long memberId, Long chatRoomId, SendMessageRequest request) {
        Long messageId = commandBus.send(request.toCommand(chatRoomId, memberId));
        ChatMessageResult result = queryBus.send(GetChatMessageQuery.builder()
                .messageId(messageId)
                .viewerId(memberId)
                .build());
        return ApiResponse.created(MessageResponse.from(result, imageUrlResolver));
    }
}
