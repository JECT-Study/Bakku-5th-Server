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

class ChatMessageStompRequestValidationTest {

    private static final String REQUEST_ID = "019adcd7-4c00-7000-8000-000000000001";
    private static final String CLIENT_MESSAGE_ID = "019adcd7-4c00-7000-8000-000000000002";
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
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-3")
    @DisplayName("STOMP 명령은 requestId와 clientMessageId에 UUID v7을 요구한다")
    void validate_requiresUuidV7Identifiers() {
        assertTrue(fields(request(REQUEST_ID, CLIENT_MESSAGE_ID, MessageType.TEXT, "안녕", null, null)).isEmpty());
        assertEquals(Set.of("requestId"), fields(request("not-uuid", CLIENT_MESSAGE_ID,
                MessageType.TEXT, "안녕", null, null)));
        assertEquals(Set.of("clientMessageId"), fields(request(REQUEST_ID,
                "019adcd7-4c00-4000-8000-000000000002", MessageType.TEXT, "안녕", null, null)));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-3")
    @DisplayName("STOMP PLACE는 place 단독 조합과 장소 필드 경계를 검증한다")
    void validate_placeRequiresExclusiveValidPlace() {
        assertTrue(fields(request(REQUEST_ID, CLIENT_MESSAGE_ID, MessageType.PLACE, null, null,
                new PlaceRequest("홍대입구역", null, 37.0, 127.0))).isEmpty());
        assertEquals(Set.of("place"), fields(request(REQUEST_ID, CLIENT_MESSAGE_ID,
                MessageType.PLACE, null, null, null)));
        assertEquals(Set.of("text"), fields(request(REQUEST_ID, CLIENT_MESSAGE_ID,
                MessageType.PLACE, "금지", null, new PlaceRequest("홍대", null, 37.0, 127.0))));
        assertEquals(Set.of("imageKeys"), fields(request(REQUEST_ID, CLIENT_MESSAGE_ID,
                MessageType.PLACE, null, List.of("chat/tmp/a.jpg"),
                new PlaceRequest("홍대", null, 37.0, 127.0))));
        assertEquals(Set.of("place.name"), fields(request(REQUEST_ID, CLIENT_MESSAGE_ID,
                MessageType.PLACE, null, null, new PlaceRequest(" ", null, 37.0, 127.0))));
    }

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-3")
    @DisplayName("STOMP TEXT와 IMAGE는 기존 REST와 같은 타입별 필드 규칙을 쓴다")
    void validate_textAndImageMatchRestRules() {
        assertEquals(Set.of("text"), fields(request(REQUEST_ID, CLIENT_MESSAGE_ID,
                MessageType.TEXT, " ", null, null)));
        assertEquals(Set.of("imageKeys"), fields(request(REQUEST_ID, CLIENT_MESSAGE_ID,
                MessageType.IMAGE, null, List.of("a", "a"), null)));
    }

    private static ChatMessageStompRequest request(String requestId, String clientMessageId, MessageType type,
                                                    String text, List<String> imageKeys, PlaceRequest place) {
        return new ChatMessageStompRequest(requestId, clientMessageId, type, text, imageKeys, place);
    }

    private static Set<String> fields(ChatMessageStompRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }
}
