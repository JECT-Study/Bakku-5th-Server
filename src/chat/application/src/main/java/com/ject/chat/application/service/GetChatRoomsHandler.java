package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomListPage;
import com.ject.chat.application.dto.ChatRoomListStatus;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.dto.query.GetChatRoomsQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GetChatRoomsHandler implements QueryHandler<GetChatRoomsQuery, ChatRoomListPage> {

    private final ChatRoomListReader chatRoomListReader;
    private final ChatMemberPort chatMemberPort;
    private final ChatPostPort chatPostPort;
    private final ChatRoomPreviewMapper chatRoomPreviewMapper;

    @Override
    @Transactional(readOnly = true)
    public ChatRoomListPage handle(GetChatRoomsQuery query) {
        List<Long> excludedCounterpartIds = chatMemberPort.getBlockRelatedMemberIds(query.viewerId());
        ChatRoomListReader.Condition condition = new ChatRoomListReader.Condition(
                query.viewerId(), query.direction(), null, excludedCounterpartIds);

        List<MatchedRow> matched = collectMatches(query, condition);
        boolean hasNext = matched.size() > query.size();
        List<MatchedRow> page = hasNext ? matched.subList(0, query.size()) : matched;

        List<ChatRoomSummaryResult> content = assembleContent(page);
        ChatRoomCursor nextCursor = hasNext ? ChatRoomResultAssembler.cursorOf(page.get(page.size() - 1).row()) : null;
        int totalUnreadCount = chatRoomListReader.sumUnreadCount(query.viewerId(), excludedCounterpartIds);

        return new ChatRoomListPage(content, nextCursor, hasNext, totalUnreadCount);
    }

    /**
     * 상태 필터를 만족하는 후보를 {@code size + 1}개 모을 때까지, 또는 원천 데이터가 끝날 때까지 후보 묶음을
     * 반복해 읽는다. 커서는 매번 마지막으로 읽은 후보(필터 통과 여부와 무관)의 것으로 전진시킨다
     */
    private List<MatchedRow> collectMatches(GetChatRoomsQuery query, ChatRoomListReader.Condition condition) {
        int limit = query.size() + 1;
        List<MatchedRow> matched = new ArrayList<>();
        ChatRoomCursor scanCursor = query.cursor();

        while (true) {
            List<ChatRoomListReader.Row> candidates = chatRoomListReader.findPage(condition, scanCursor, limit);
            if (candidates.isEmpty()) {
                break;
            }

            Map<Long, ChatPostInfo> postsById = findPostsById(candidates);
            for (ChatRoomListReader.Row candidate : candidates) {
                ChatPostInfo post = postsById.get(candidate.postId());
                if (post == null) {
                    throw new IllegalStateException(
                            "채팅 목록 조립에 필요한 게시글 정보가 없습니다. postId=" + candidate.postId());
                }
                if (matchesStatus(query.status(), post)) {
                    matched.add(new MatchedRow(candidate, post));
                }
            }

            boolean sourceExhausted = candidates.size() < limit;
            if (matched.size() > query.size() || sourceExhausted) {
                break;
            }
            ChatRoomListReader.Row lastCandidate = candidates.get(candidates.size() - 1);
            scanCursor = new ChatRoomCursor(lastCandidate.lastMessageCreatedAt(), lastCandidate.lastMessageId());
        }
        return matched;
    }

    private Map<Long, ChatPostInfo> findPostsById(List<ChatRoomListReader.Row> candidates) {
        List<Long> postIds = candidates.stream().map(ChatRoomListReader.Row::postId).distinct().toList();
        return chatPostPort.findAllByIds(postIds).stream()
                .collect(Collectors.toMap(ChatPostInfo::id, Function.identity()));
    }

    private List<ChatRoomSummaryResult> assembleContent(List<MatchedRow> page) {
        List<Long> counterpartIds = page.stream()
                .map(matchedRow -> matchedRow.row().counterpartId())
                .distinct()
                .toList();
        Map<Long, ChatMemberInfo> membersById = chatMemberPort.getSummaries(counterpartIds).stream()
                .collect(Collectors.toMap(ChatMemberInfo::userId, Function.identity()));

        return page.stream()
                .map(matchedRow -> {
                    ChatMemberInfo counterpart = membersById.get(matchedRow.row().counterpartId());
                    if (counterpart == null) {
                        throw new IllegalStateException(
                                "채팅 목록 조립에 필요한 회원 정보가 없습니다. memberId=" + matchedRow.row().counterpartId());
                    }
                    return ChatRoomResultAssembler.toResult(
                            matchedRow.row(), matchedRow.post(), counterpart, chatRoomPreviewMapper);
                })
                .toList();
    }

    private static boolean matchesStatus(ChatRoomListStatus statusFilter, ChatPostInfo post) {
        return statusFilter == null || statusFilter == ChatRoomResultAssembler.badgeOf(post.status());
    }

    private record MatchedRow(ChatRoomListReader.Row row, ChatPostInfo post) {
    }
}
