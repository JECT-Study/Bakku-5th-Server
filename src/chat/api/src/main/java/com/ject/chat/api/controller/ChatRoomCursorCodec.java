package com.ject.chat.api.controller;

import com.ject.chat.api.exception.InvalidCursorException;
import com.ject.chat.application.dto.ChatRoomCursor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CH-1 채팅 목록 커서. (마지막 메시지 시각, ID) 조합을 Base64 URL JSON {"t":"...","id":N}으로 담는다
 */
final class ChatRoomCursorCodec {

    // long 양수 최대값(Long.MAX_VALUE)이 19자리이므로 자리수는 19까지 형식만 허용하고, 범위 초과는
    // Long.valueOf의 NumberFormatException(IllegalArgumentException)을 InvalidCursorException으로 바꾼다
    private static final Pattern FORMAT = Pattern.compile("^\\{\"t\":\"([^\"]+)\",\"id\":(\\d{1,19})}$");

    private ChatRoomCursorCodec() {
    }

    static String encode(ChatRoomCursor cursor) {
        if (cursor == null) {
            return null;
        }
        String json = "{\"t\":\"" + cursor.lastMessageCreatedAt() + "\",\"id\":" + cursor.lastMessageId() + "}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    static ChatRoomCursor decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String json = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            Matcher matcher = FORMAT.matcher(json);
            if (matcher.matches()) {
                Instant lastMessageCreatedAt = Instant.parse(matcher.group(1));
                Long lastMessageId = Long.valueOf(matcher.group(2));
                if (lastMessageId <= 0) {
                    throw new InvalidCursorException(cursor);
                }
                return new ChatRoomCursor(lastMessageCreatedAt, lastMessageId);
            }
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new InvalidCursorException(cursor);
        }
        throw new InvalidCursorException(cursor);
    }
}
