package com.ject.chat.api.controller;

import com.ject.chat.api.controller.api.OpsChatMessageApi;
import com.ject.chat.api.dto.response.CursorPageResponse;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.chat.application.dto.ChatMessagePage;
import com.ject.chat.application.dto.query.GetOpsChatMessagesQuery;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.image.ImageUrlResolver;
import com.ject.common.web.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class OpsChatMessageController implements OpsChatMessageApi {

    private final QueryBus queryBus;
    private final ImageUrlResolver imageUrlResolver;

    @Override
    public ApiResponse<CursorPageResponse<MessageResponse>> getMessages(Long chatRoomId, String cursor,
                                                                          Integer size) {
        GetOpsChatMessagesQuery query = new GetOpsChatMessagesQuery(chatRoomId, ChatMessageCursor.decode(cursor),
                size);
        ChatMessagePage page = queryBus.send(query);
        List<MessageResponse> messages = page.content().stream()
                .map(result -> MessageResponse.from(result, imageUrlResolver)).toList();
        return ApiResponse.success(new CursorPageResponse<>(messages,
                ChatMessageCursor.encode(page.nextCursorMessageId()), page.hasNext()));
    }
}
