package com.ject.chat.api.controller;

import com.ject.chat.api.controller.api.ChatRoomApi;
import com.ject.chat.api.dto.enums.LeaveImpact;
import com.ject.chat.api.dto.enums.RoomStatus;
import com.ject.chat.api.dto.request.ReadMessagesRequest;
import com.ject.chat.api.dto.request.UpdateRoomNotificationRequest;
import com.ject.chat.api.dto.response.ChatRoomListResponse;
import com.ject.chat.api.dto.response.ChatRoomResponse;
import com.ject.chat.api.dto.response.ChatRoomSummaryResponse;
import com.ject.chat.api.dto.response.CounterpartResponse;
import com.ject.chat.api.dto.response.CursorPageResponse;
import com.ject.chat.api.dto.response.LeaveChatRoomResponse;
import com.ject.chat.api.dto.response.ReadMessagesResponse;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomListPage;
import com.ject.chat.application.dto.ChatRoomPage;
import com.ject.chat.application.dto.ReadMessagesResult;
import com.ject.chat.application.dto.query.GetChatRoomDetailQuery;
import com.ject.chat.application.dto.query.GetChatRoomsQuery;
import com.ject.chat.application.dto.query.GetPostChatRoomsQuery;
import com.ject.common.core.cqrs.command.CommandBus;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.image.ImageUrlResolver;
import com.ject.common.web.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.ject.chat.api.controller.ChatStubData.COUNTERPART_ID;
import static com.ject.chat.api.controller.ChatStubData.COUNTERPART_NICKNAME;
import static com.ject.chat.api.controller.ChatStubData.EXCHANGE_ID;

@RestController
@RequiredArgsConstructor
public class ChatRoomController implements ChatRoomApi {

    private final QueryBus queryBus;
    private final CommandBus commandBus;
    private final ImageUrlResolver imageUrlResolver;

    @Override
    public ApiResponse<ChatRoomListResponse> getChatRooms(
            Long memberId, com.ject.chat.api.dto.enums.ChatRoomListStatus status,
            com.ject.chat.api.dto.enums.ChatRoomDirection direction, String cursor, Integer size) {
        GetChatRoomsQuery query = new GetChatRoomsQuery(
                memberId,
                toApplicationEnum(status, com.ject.chat.application.dto.ChatRoomListStatus.class),
                toApplicationEnum(direction, com.ject.chat.application.dto.ChatRoomDirection.class),
                ChatRoomCursorCodec.decode(cursor),
                size);
        ChatRoomListPage page = queryBus.send(query);
        List<ChatRoomSummaryResponse> content = page.content().stream()
                .map(result -> ChatRoomSummaryResponse.from(result, imageUrlResolver))
                .toList();
        return ApiResponse.success(new ChatRoomListResponse(
                content, ChatRoomCursorCodec.encode(page.nextCursor()), page.hasNext(), page.totalUnreadCount()));
    }

    @Override
    public ApiResponse<CursorPageResponse<ChatRoomSummaryResponse>> getPostChatRooms(
            Long memberId, Long postId, String cursor, Integer size) {
        GetPostChatRoomsQuery query = new GetPostChatRoomsQuery(
                memberId, postId, ChatRoomCursorCodec.decode(cursor), size);
        ChatRoomPage page = queryBus.send(query);
        List<ChatRoomSummaryResponse> content = page.content().stream()
                .map(result -> ChatRoomSummaryResponse.from(result, imageUrlResolver))
                .toList();
        return ApiResponse.success(new CursorPageResponse<>(
                content, ChatRoomCursorCodec.encode(page.nextCursor()), page.hasNext()));
    }

    private static <E extends Enum<E>> E toApplicationEnum(Enum<?> apiEnum, Class<E> applicationType) {
        return apiEnum == null ? null : Enum.valueOf(applicationType, apiEnum.name());
    }

    @Override
    public ApiResponse<ChatRoomResponse> getChatRoom(Long memberId, Long chatRoomId) {
        ChatRoomDetailResult result = queryBus.send(new GetChatRoomDetailQuery(chatRoomId, memberId));
        return ApiResponse.success(ChatRoomResponse.from(result));
    }

    @Override
    public ApiResponse<ReadMessagesResponse> readMessages(Long memberId, Long chatRoomId,
                                                           ReadMessagesRequest request) {
        ReadMessagesResult result = commandBus.send(request.toCommand(chatRoomId, memberId));
        return ApiResponse.success(ReadMessagesResponse.from(result));
    }

    @Override
    public ApiResponse<ChatRoomResponse> updateNotification(Long chatRoomId, UpdateRoomNotificationRequest request) {
        return ApiResponse.success(chatRoom(chatRoomId, request.enabled()));
    }

    @Override
    public ApiResponse<LeaveChatRoomResponse> leaveChatRoom(Long chatRoomId) {
        return ApiResponse.success(new LeaveChatRoomResponse(chatRoomId, true, false));
    }

    private static ChatRoomResponse chatRoom(Long chatRoomId, boolean notificationEnabled) {
        return new ChatRoomResponse(
                chatRoomId, EXCHANGE_ID, RoomStatus.OPEN, null,
                new CounterpartResponse(COUNTERPART_ID, COUNTERPART_NICKNAME, 5, false),
                notificationEnabled, LeaveImpact.NONE, 117L);
    }
}
