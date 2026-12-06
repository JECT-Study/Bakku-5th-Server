package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomStateDeliveryResult;
import com.ject.chat.application.dto.query.GetChatRoomStateDeliveriesQuery;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import com.ject.common.core.cqrs.query.QueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * #277 방 상태 변경 발행 대상 조회. 방의 현재 참여자({@code leftAt == null})마다 CH-2 상세 조립 규칙을
 * 재사용해 수신자별 최신 상태 스냅샷을 만든다
 */
@Service
@RequiredArgsConstructor
public class GetChatRoomStateDeliveriesHandler
        implements QueryHandler<GetChatRoomStateDeliveriesQuery, List<ChatRoomStateDeliveryResult>> {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomDetailAssembler chatRoomDetailAssembler;

    @Override
    @Transactional(readOnly = true)
    public List<ChatRoomStateDeliveryResult> handle(GetChatRoomStateDeliveriesQuery query) {
        ChatRoom chatRoom = chatRoomRepository.findById(query.chatRoomId())
                .orElseThrow(() -> new ChatException(ChatErrorCode.CHAT_ROOM_NOT_FOUND));

        List<ChatRoomStateDeliveryResult> deliveries = new ArrayList<>();
        for (ChatParticipant participant : chatRoom.getParticipants()) {
            if (participant.hasLeft()) {
                continue;
            }
            ChatParticipant counterpart = chatRoom.counterpartOf(participant.getMemberId());
            ChatRoomDetailResult detail = chatRoomDetailAssembler.assemble(chatRoom, participant, counterpart);
            deliveries.add(new ChatRoomStateDeliveryResult(participant.getMemberId(), detail));
        }
        return deliveries;
    }
}
