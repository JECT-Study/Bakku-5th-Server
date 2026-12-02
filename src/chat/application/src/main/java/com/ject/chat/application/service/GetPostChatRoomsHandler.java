package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDirection;
import com.ject.chat.application.dto.ChatRoomPage;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.dto.query.GetPostChatRoomsQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GetPostChatRoomsHandler implements QueryHandler<GetPostChatRoomsQuery, ChatRoomPage> {

    private final ChatRoomListReader chatRoomListReader;
    private final ChatMemberPort chatMemberPort;
    private final ChatPostPort chatPostPort;
    private final ChatRoomPreviewMapper chatRoomPreviewMapper;

    @Override
    @Transactional(readOnly = true)
    public ChatRoomPage handle(GetPostChatRoomsQuery query) {
        ChatPostInfo post = chatPostPort.findAllByIds(List.of(query.postId())).stream()
                .findFirst()
                .orElseThrow(() -> new ChatException(ChatErrorCode.POST_NOT_FOUND));
        if (!post.authorId().equals(query.viewerId())) {
            throw new ChatException(ChatErrorCode.NOT_POST_AUTHOR);
        }

        List<Long> excludedCounterpartIds = chatMemberPort.getBlockRelatedMemberIds(query.viewerId());
        ChatRoomListReader.Condition condition = new ChatRoomListReader.Condition(
                query.viewerId(), ChatRoomDirection.RECEIVED, query.postId(), excludedCounterpartIds);

        int limit = query.size() + 1;
        List<ChatRoomListReader.Row> rows = chatRoomListReader.findPage(condition, query.cursor(), limit);
        boolean hasNext = rows.size() > query.size();
        List<ChatRoomListReader.Row> page = hasNext ? rows.subList(0, query.size()) : rows;

        List<ChatRoomSummaryResult> content = assembleContent(page, post);
        ChatRoomCursor nextCursor = hasNext ? ChatRoomResultAssembler.cursorOf(page.get(page.size() - 1)) : null;

        return new ChatRoomPage(content, nextCursor, hasNext);
    }

    private List<ChatRoomSummaryResult> assembleContent(List<ChatRoomListReader.Row> page, ChatPostInfo post) {
        List<Long> counterpartIds = page.stream().map(ChatRoomListReader.Row::counterpartId).distinct().toList();
        Map<Long, ChatMemberInfo> membersById = chatMemberPort.getSummaries(counterpartIds).stream()
                .collect(Collectors.toMap(ChatMemberInfo::userId, Function.identity()));

        return page.stream()
                .map(row -> {
                    ChatMemberInfo counterpart = membersById.get(row.counterpartId());
                    if (counterpart == null) {
                        throw new IllegalStateException(
                                "채팅 목록 조립에 필요한 회원 정보가 없습니다. memberId=" + row.counterpartId());
                    }
                    return ChatRoomResultAssembler.toResult(row, post, counterpart, chatRoomPreviewMapper);
                })
                .toList();
    }
}
