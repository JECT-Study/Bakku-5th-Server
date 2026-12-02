package com.ject.chat.api.dto.request;

import com.ject.chat.api.dto.enums.MessageType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
class SendMessageRequestValidationTest {

    private static final String UUID_V7 = "01933f5e-7b2a-7000-8000-000000000001";
    private static jakarta.validation.ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    @DisplayName("clientMessageId는 표준 UUID v7만 허용한다")
    void validate_clientMessageId_acceptsOnlyUuidV7() {
        assertTrue(fields(request(UUID_V7, MessageType.TEXT, "a", null, null)).isEmpty());
        assertEquals(Set.of("clientMessageId"),
                fields(request("01933f5e-7b2a-4000-8000-000000000001", MessageType.TEXT, "a", null, null)));
        assertEquals(Set.of("clientMessageId"),
                fields(request("xxxxxxxx-xxxx-7xxx-xxxx-xxxxxxxxxxxx", MessageType.TEXT, "a", null, null)));
        assertEquals(Set.of("clientMessageId"),
                fields(request("1-1-7000-8000-1", MessageType.TEXT, "a", null, null)));
        assertEquals(Set.of("clientMessageId"), fields(request(null, MessageType.TEXT, "a", null, null)));
    }

    @Test
    @DisplayName("TEXT는 공백 아닌 1~1,000자와 text 단독 조합만 허용한다")
    void validate_text_enforcesLengthAndExclusiveFields() {
        assertTrue(fields(request(UUID_V7, MessageType.TEXT, "a", null, null)).isEmpty());
        assertTrue(fields(request(UUID_V7, MessageType.TEXT, "a".repeat(1000), null, null)).isEmpty());
        assertEquals(Set.of("text"), fields(request(UUID_V7, MessageType.TEXT, "", null, null)));
        assertEquals(Set.of("text"), fields(request(UUID_V7, MessageType.TEXT, "   ", null, null)));
        assertEquals(Set.of("text"), fields(request(UUID_V7, MessageType.TEXT, "a".repeat(1001), null, null)));
        assertEquals(Set.of("imageKeys"),
                fields(request(UUID_V7, MessageType.TEXT, "a", List.of("chat/tmp/a.jpg"), null)));
        assertEquals(Set.of("place"),
                fields(request(UUID_V7, MessageType.TEXT, "a", null, place())));
    }

    @Test
    @DisplayName("IMAGE는 공백·중복 없는 key 1~5개와 imageKeys 단독 조합만 허용한다")
    void validate_image_enforcesCountDistinctAndExclusiveFields() {
        assertTrue(fields(request(UUID_V7, MessageType.IMAGE, null, List.of("chat/tmp/a.jpg"), null)).isEmpty());
        assertTrue(fields(request(UUID_V7, MessageType.IMAGE, null,
                List.of("a", "b", "c", "d", "e"), null)).isEmpty());
        assertEquals(Set.of("imageKeys"), fields(request(UUID_V7, MessageType.IMAGE, null, List.of(), null)));
        assertEquals(Set.of("imageKeys"), fields(request(UUID_V7, MessageType.IMAGE, null,
                List.of("a", "b", "c", "d", "e", "f"), null)));
        assertEquals(Set.of("imageKeys"),
                fields(request(UUID_V7, MessageType.IMAGE, null, List.of("a", " "), null)));
        assertEquals(Set.of("imageKeys"),
                fields(request(UUID_V7, MessageType.IMAGE, null, List.of("a", "a"), null)));
        assertEquals(Set.of("text"),
                fields(request(UUID_V7, MessageType.IMAGE, "금지", List.of("a"), null)));
        assertEquals(Set.of("place"),
                fields(request(UUID_V7, MessageType.IMAGE, null, List.of("a"), place())));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-3")
    @DisplayName("PLACE는 유효한 place 단독 조합만 허용한다")
    void validate_place_requiresPlaceAndRejectsOtherFields() {
        assertTrue(fields(request(UUID_V7, MessageType.PLACE, null, null, place())).isEmpty());
        assertEquals(Set.of("place"), fields(request(UUID_V7, MessageType.PLACE, null, null, null)));
        assertEquals(Set.of("text"), fields(request(UUID_V7, MessageType.PLACE, "금지", null, place())));
        assertEquals(Set.of("imageKeys"), fields(request(UUID_V7, MessageType.PLACE, null,
                List.of("chat/tmp/a.jpg"), place())));
    }

    private static SendMessageRequest request(String clientMessageId, MessageType type, String text,
                                              List<String> imageKeys, PlaceRequest place) {
        return new SendMessageRequest(clientMessageId, type, text, imageKeys, place);
    }

    private static PlaceRequest place() {
        return new PlaceRequest("홍대입구역", "서울", 37.0, 127.0);
    }

    private static Set<String> fields(SendMessageRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }
}
