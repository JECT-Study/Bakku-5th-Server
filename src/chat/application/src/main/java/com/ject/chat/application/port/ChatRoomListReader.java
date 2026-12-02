package com.ject.chat.application.port;

import com.ject.chat.application.dto.ChatMessageCardType;
import com.ject.chat.application.dto.ChatMessageSystemCode;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDirection;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * CH-1 채팅 목록의 chat BC 로컬 데이터(방·참여자·마지막 메시지·안 읽은 수)를 일괄 조회하는 Port. post·user
 * 정보는 담지 않는다
 */
public interface ChatRoomListReader {

    /**
     * 최근 메시지순 후보를 {@code limit + 1}건까지 조회해 hasNext 판정 여지를 남긴다. 정렬은
     * {@code lastMessageCreatedAt DESC, lastMessageId DESC}다
     */
    List<Row> findPage(Condition condition, ChatRoomCursor cursor, int limit);

    /**
     * 조회 회원에게 노출 가능한(제외 대상이 아닌) 전체 방의 안 읽은 수 합계
     *
     * @param excludedCounterpartIds 차단 관계 등으로 제외할 상대 회원 ID
     */
    int sumUnreadCount(Long viewerId, List<Long> excludedCounterpartIds);

    /**
     * 조회 회원이 현재 참여자(leftAt is null)이고 제외 상대가 아닌 방 한 건을 조회한다 (#202). 0건은
     * {@code Optional.empty()}, 2건 이상은 데이터 불변식 위반으로 명시적으로 실패한다
     *
     * @param excludedCounterpartIds 차단 관계 등으로 제외할 상대 회원 ID
     */
    Optional<Row> findByChatRoomId(Long viewerId, Long chatRoomId, List<Long> excludedCounterpartIds);

    /**
     * @param viewerId                조회 회원. 현재 참여자(leftAt is null)인 방만 대상이다
     * @param direction                요청 방향 필터. null이면 전체
     * @param postId                   게시글별 목록일 때만 설정한다. 전체 목록이면 null
     * @param excludedCounterpartIds   제외할 상대 회원 ID (차단 관계)
     */
    record Condition(Long viewerId, ChatRoomDirection direction, Long postId, List<Long> excludedCounterpartIds) {
    }

    /**
     * chat 로컬 데이터와 마지막 메시지 원시 값 한 행. post·상대 회원 정보는 Handler가 Port로 일괄 조회해 조립한다
     *
     * @param counterpartId           상대 회원 ID
     * @param counterpartLeft         상대 참여자가 이 방을 나갔는지
     * @param viewerIsRequester       조회 회원이 이 방의 요청자(REQUESTER)인지. 게시자(OWNER)면 false.
     *                                EXCHANGE_ITEMS 카드 미리보기에서 받은 요청·보낸 요청 문구를 가른다
     * @param lastMessageSenderId     마지막 메시지를 보낸 회원. SYSTEM·CARD는 null
     * @param lastMessageType         마지막 메시지 타입
     * @param lastMessageText         TEXT 마지막 메시지의 본문. 그 외 타입은 null
     * @param lastMessageSystemCode   SYSTEM 마지막 메시지의 코드. 그 외 타입은 null
     * @param lastMessageSystemText   SYSTEM 마지막 메시지의 저장된 서버 문구. 그 외 타입은 null
     * @param lastMessageCardType     CARD 마지막 메시지의 카드 종류. 그 외 타입은 null
     * @param unreadCount             조회 회원 기준 이 방의 안 읽은 수
     */
    record Row(
            Long chatRoomId,
            Long exchangeId,
            Long postId,
            Long counterpartId,
            boolean counterpartLeft,
            boolean viewerIsRequester,
            Long lastMessageId,
            Instant lastMessageCreatedAt,
            Long lastMessageSenderId,
            ChatMessageType lastMessageType,
            String lastMessageText,
            ChatMessageSystemCode lastMessageSystemCode,
            String lastMessageSystemText,
            ChatMessageCardType lastMessageCardType,
            int unreadCount,
            boolean notificationEnabled
    ) {
    }
}
