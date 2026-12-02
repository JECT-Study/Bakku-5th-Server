package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatRoomRealtimeDeliveryResult;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.dto.query.GetChatRoomRealtimeDeliveryQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 회원 한 명 기준 의미 이벤트 발행에 필요한 realtime delivery 스냅샷을 CH-1과 같은 규칙으로 조립한다 (#210)
 */
@Service
@RequiredArgsConstructor
public class GetChatRoomRealtimeDeliveryHandler
        implements QueryHandler<GetChatRoomRealtimeDeliveryQuery, ChatRoomRealtimeDeliveryResult> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomListReader chatRoomListReader;
    private final ChatMemberPort chatMemberPort;
    private final ChatPostPort chatPostPort;
    private final ChatRoomPreviewMapper chatRoomPreviewMapper;

    @Override
    @Transactional(readOnly = true)
    public ChatRoomRealtimeDeliveryResult handle(GetChatRoomRealtimeDeliveryQuery query) {
        ChatRoom room = chatRoomRepository.findById(query.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        room.currentParticipantOf(query.viewerMemberId());

        List<Long> excludedCounterpartIds = chatMemberPort.getBlockRelatedMemberIds(query.viewerMemberId());

        ChatRoomListReader.Row row = chatRoomListReader
                .findByChatRoomId(query.viewerMemberId(), query.chatRoomId(), excludedCounterpartIds)
                .orElseThrow(() -> new IllegalStateException(
                        "realtime delivery 조립에 필요한 방 목록 행이 없습니다. chatRoomId=" + query.chatRoomId()));
        ChatPostInfo post = postOf(row.postId());
        ChatMemberInfo counterpart = counterpartOf(row.counterpartId());

        ChatRoomSummaryResult roomSummary = ChatRoomResultAssembler.toResult(
                row, post, counterpart, chatRoomPreviewMapper);
        int totalUnreadCount = chatRoomListReader.sumUnreadCount(query.viewerMemberId(), excludedCounterpartIds);

        return new ChatRoomRealtimeDeliveryResult(roomSummary, totalUnreadCount);
    }

    private ChatPostInfo postOf(Long postId) {
        return chatPostPort.findAllByIds(List.of(postId)).stream()
                .filter(post -> post.id().equals(postId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "realtime delivery 조립에 필요한 게시글 정보가 없습니다. postId=" + postId));
    }

    private ChatMemberInfo counterpartOf(Long memberId) {
        ChatMemberInfo summary = chatMemberPort.getSummary(memberId);
        if (summary == null) {
            throw new IllegalStateException(
                    "realtime delivery 조립에 필요한 회원 정보가 없습니다. memberId=" + memberId);
        }
        return summary;
    }
}
