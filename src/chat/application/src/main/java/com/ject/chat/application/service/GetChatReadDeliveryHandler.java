package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatReadDeliveryResult;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.dto.query.GetChatReadDeliveryQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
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
 * 읽음 위치가 실제로 전진했을 때 방 이벤트·사용자 전역 이벤트 발행에 필요한 스냅샷을 조립한다 (#202)
 */
@Service
@RequiredArgsConstructor
public class GetChatReadDeliveryHandler implements QueryHandler<GetChatReadDeliveryQuery, ChatReadDeliveryResult> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomListReader chatRoomListReader;
    private final ChatMemberPort chatMemberPort;
    private final ChatPostPort chatPostPort;
    private final ChatRoomPreviewMapper chatRoomPreviewMapper;

    @Override
    @Transactional(readOnly = true)
    public ChatReadDeliveryResult handle(GetChatReadDeliveryQuery query) {
        ChatRoom room = chatRoomRepository.findById(query.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));
        room.currentParticipantOf(query.readerMemberId());

        List<Long> recipientMemberIds = currentRecipientsOf(room);
        List<Long> excludedCounterpartIds = chatMemberPort.getBlockRelatedMemberIds(query.readerMemberId());

        ChatRoomListReader.Row row = chatRoomListReader
                .findByChatRoomId(query.readerMemberId(), query.chatRoomId(), excludedCounterpartIds)
                .orElseThrow(() -> new IllegalStateException(
                        "읽음 전달 조립에 필요한 방 목록 행이 없습니다. chatRoomId=" + query.chatRoomId()));
        ChatPostInfo post = postOf(row.postId());
        ChatMemberInfo counterpart = counterpartOf(row.counterpartId());

        ChatRoomSummaryResult roomSummary = ChatRoomResultAssembler.toResult(
                row, post, counterpart, chatRoomPreviewMapper);
        int totalUnreadCount = chatRoomListReader.sumUnreadCount(query.readerMemberId(), excludedCounterpartIds);

        return new ChatReadDeliveryResult(recipientMemberIds, roomSummary, totalUnreadCount);
    }

    private ChatPostInfo postOf(Long postId) {
        return chatPostPort.findAllByIds(List.of(postId)).stream()
                .filter(post -> post.id().equals(postId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "읽음 전달 조립에 필요한 게시글 정보가 없습니다. postId=" + postId));
    }

    private ChatMemberInfo counterpartOf(Long memberId) {
        ChatMemberInfo summary = chatMemberPort.getSummary(memberId);
        if (summary == null) {
            throw new IllegalStateException(
                    "읽음 전달 조립에 필요한 회원 정보가 없습니다. memberId=" + memberId);
        }
        return summary;
    }

    private static List<Long> currentRecipientsOf(ChatRoom room) {
        return room.getParticipants().stream()
                .filter(participant -> !participant.hasLeft())
                .map(ChatParticipant::getMemberId)
                .toList();
    }
}
