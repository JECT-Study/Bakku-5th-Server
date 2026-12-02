package com.ject.chat.domain.domain.message;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlaceContentTest {

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-3")
    @DisplayName("PLACE 이름·주소·좌표 경계값을 검증한다")
    void create_validatesNameAddressAndCoordinates() {
        assertDoesNotThrow(() -> new PlaceContent("가", null, -90, -180));
        assertDoesNotThrow(() -> new PlaceContent("가".repeat(100), "나".repeat(255), 90, 180));

        assertThrows(IllegalArgumentException.class, () -> new PlaceContent(" ", null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PlaceContent("가".repeat(101), null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PlaceContent("가", "나".repeat(256), 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PlaceContent("가", null, Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new PlaceContent("가", null, 0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> new PlaceContent("가", null, 90.0001, 0));
        assertThrows(IllegalArgumentException.class, () -> new PlaceContent("가", null, 0, -180.0001));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-5")
    @Tag("AC:200-chat-message-send:AC-8")
    @DisplayName("PLACE 메시지는 복원되고 필드가 달라지면 fingerprint도 달라진다")
    void message_roundTripsAndFingerprintDistinguishesFields() {
        ChatMessage original = ChatMessage.createPlace(5L, 101L, "client-1",
                new PlaceContent("홍대입구역", null, 37.5571, 126.9245));
        ChatMessage changedAddress = ChatMessage.createPlace(5L, 101L, "client-1",
                new PlaceContent("홍대입구역", "서울", 37.5571, 126.9245));

        ChatMessage restored = ChatMessage.of(10L, 5L, 101L, ChatMessageType.PLACE,
                original.getContent(), "client-1", original.getRequestFingerprint(),
                java.time.Instant.EPOCH, java.time.Instant.EPOCH);

        assertEquals(ChatMessageType.PLACE, restored.getType());
        assertEquals(original.getContent(), restored.getContent());
        assertNotEquals(original.getRequestFingerprint(), changedAddress.getRequestFingerprint());
        assertThrows(IllegalArgumentException.class, () -> ChatMessage.of(10L, 5L, 101L,
                ChatMessageType.TEXT, original.getContent(), "client-1", java.time.Instant.EPOCH,
                java.time.Instant.EPOCH));
    }
}
