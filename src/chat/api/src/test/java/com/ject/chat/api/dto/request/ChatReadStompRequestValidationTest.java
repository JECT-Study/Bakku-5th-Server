package com.ject.chat.api.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("202-chat-read-realtime-sync")
class ChatReadStompRequestValidationTest {

    private static final String REQUEST_ID = "019adcd7-4c00-7000-8000-000000000001";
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
    @Tag("AC:202-chat-read-realtime-sync:AC-1")
    @DisplayName("읽음 STOMP 요청은 UUID v7 requestId와 양수 메시지 ID를 요구한다")
    void validate_requiresUuidV7RequestIdAndPositiveMessageId() {
        assertTrue(fields(new ChatReadStompRequest(REQUEST_ID, 121L)).isEmpty());
        assertEquals(Set.of("requestId"), fields(new ChatReadStompRequest("not-uuid", 121L)));
        assertEquals(Set.of("lastReadMessageId"), fields(new ChatReadStompRequest(REQUEST_ID, null)));
        assertEquals(Set.of("lastReadMessageId"), fields(new ChatReadStompRequest(REQUEST_ID, 0L)));
        assertEquals(Set.of("lastReadMessageId"), fields(new ChatReadStompRequest(REQUEST_ID, -1L)));
    }

    private static Set<String> fields(ChatReadStompRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }
}
