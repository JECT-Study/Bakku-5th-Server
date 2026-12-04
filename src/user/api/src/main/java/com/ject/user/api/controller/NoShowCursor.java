package com.ject.user.api.controller;

import com.ject.user.api.exception.InvalidCursorException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 노쇼 기록 목록 커서. 다른 목록과 같은 형식(Base64 URL `{"id":N}`)이고, 담는 값은 약속 id다.
 */
final class NoShowCursor {

    private static final Pattern FORMAT = Pattern.compile("^\\{\"id\":(\\d{1,18})}$");

    private NoShowCursor() {
    }

    static String encode(Long appointmentId) {
        if (appointmentId == null) {
            return null;
        }
        String json = "{\"id\":" + appointmentId + "}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    static Long decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String json = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            Matcher matcher = FORMAT.matcher(json);
            if (matcher.matches()) {
                return Long.valueOf(matcher.group(1));
            }
        } catch (IllegalArgumentException e) {
            throw new InvalidCursorException(cursor);
        }
        throw new InvalidCursorException(cursor);
    }
}
