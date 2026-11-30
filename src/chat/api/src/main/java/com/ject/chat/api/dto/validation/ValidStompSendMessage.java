package com.ject.chat.api.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * STOMP SEND 요청의 type별로 함께 올 수 있는 필드 조합을 검증한다 (AC-3). PLACE · SYSTEM · CARD는 조합
 * 검증을 통과시켜 Handler가 {@code CHAT_006}으로 거부하게 둔다
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidStompSendMessageValidator.class)
public @interface ValidStompSendMessage {
    String message() default "요청 형식이 올바르지 않습니다.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
