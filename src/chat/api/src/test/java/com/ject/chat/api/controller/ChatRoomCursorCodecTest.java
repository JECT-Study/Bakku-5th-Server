package com.ject.chat.api.controller;

import com.ject.chat.api.exception.InvalidCursorException;
import com.ject.chat.application.dto.ChatRoomCursor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("179-chat-room-list")
@Tag("AC:179-chat-room-list:AC-3")
@Tag("AC:179-chat-room-list:AC-11")
class ChatRoomCursorCodecTest {

    @Test
    @DisplayName("BIGINT 최대 메시지 ID를 포함한 커서를 손실 없이 왕복한다")
    void encodeAndDecode_longMaxMessageId_roundTrips() {
        ChatRoomCursor cursor = new ChatRoomCursor(
                Instant.parse("2026-11-29T03:00:00Z"), Long.MAX_VALUE);

        assertEquals(cursor, ChatRoomCursorCodec.decode(ChatRoomCursorCodec.encode(cursor)));
    }

    @Test
    @DisplayName("BIGINT 범위를 넘는 메시지 ID는 잘못된 커서다")
    void decode_overflowMessageId_throwsInvalidCursor() {
        String json = "{\"t\":\"2026-11-29T03:00:00Z\",\"id\":9223372036854775808}";
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));

        assertThrows(InvalidCursorException.class, () -> ChatRoomCursorCodec.decode(encoded));
    }
}
