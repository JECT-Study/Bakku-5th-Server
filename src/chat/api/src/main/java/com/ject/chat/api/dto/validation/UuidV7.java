package com.ject.chat.api.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 하이픈을 포함한 표준 UUID 문자열이면서 버전이 7인지 검증한다. null은 통과 (필수 여부는 {@code @NotBlank}가 맡는다)
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = UuidV7Validator.class)
public @interface UuidV7 {
    String message() default "UUID v7 형식이어야 합니다.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
