package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessageCardType;
import com.ject.chat.application.dto.ChatMessageSystemCode;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.port.ChatRoomListReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Tag("179-chat-room-list")
class ChatRoomPreviewMapperTest {

    private final ChatRoomPreviewMapper mapper = new ChatRoomPreviewMapper();

    @Test
    @Tag("AC:179-chat-room-list:AC-5")
    @DisplayName("TEXT IMAGE SYSTEM은 저장 본문과 고정 미리보기를 사용한다")
    void map_textImageAndSystem_usesExpectedPreview() {
        assertEquals("안녕하세요", mapper.map(row(ChatMessageType.TEXT, "안녕하세요", null, null, null, false)));
        assertEquals("사진", mapper.map(row(ChatMessageType.IMAGE, null, null, null, null, false)));
        assertEquals("게시글이 수정됐어요", mapper.map(row(ChatMessageType.SYSTEM, null,
                ChatMessageSystemCode.ATTACHED_POST_UPDATED, "게시글이 수정됐어요", null, false)));
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-5")
    @DisplayName("최초 제품 카드는 조회 회원 역할에 따라 받은 요청과 보낸 요청을 구분한다")
    void map_exchangeItemsCard_usesViewerRole() {
        assertEquals("교환 요청이 왔어요", mapper.map(row(ChatMessageType.CARD, null, null, null,
                ChatMessageCardType.EXCHANGE_ITEMS, false)));
        assertEquals("교환 요청을 보냈어요", mapper.map(row(ChatMessageType.CARD, null, null, null,
                ChatMessageCardType.EXCHANGE_ITEMS, true)));
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-5")
    @DisplayName("모든 카드 종류는 빈 문자열이 아닌 고정 미리보기를 가진다")
    void map_everyCardType_returnsNonBlankPreview() {
        for (ChatMessageCardType cardType : ChatMessageCardType.values()) {
            String preview = mapper.map(row(ChatMessageType.CARD, null, null, null, cardType, false));
            assertFalse(preview.isBlank(), cardType + " 미리보기가 비어 있습니다.");
        }
    }

    private static ChatRoomListReader.Row row(
            ChatMessageType type,
            String text,
            ChatMessageSystemCode systemCode,
            String systemText,
            ChatMessageCardType cardType,
            boolean viewerIsRequester
    ) {
        return new ChatRoomListReader.Row(1L, 2L, 3L, 4L, false, viewerIsRequester,
                5L, Instant.parse("2026-11-29T01:00:00Z"), null, type, text, systemCode,
                systemText, cardType, 0, true);
    }
}
