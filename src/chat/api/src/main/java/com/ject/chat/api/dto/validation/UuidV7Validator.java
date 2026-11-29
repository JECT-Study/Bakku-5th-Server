package com.ject.chat.api.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.UUID;

public class UuidV7Validator implements ConstraintValidator<UuidV7, String> {

    private static final int UUID_VERSION_7 = 7;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        try {
            UUID uuid = UUID.fromString(value);
            // UUID.fromString은 "1-1-7000-8000-1" 같은 축약형도 성분별 16진수로 파싱해 받아준다.
            // 표준 형식만 허용하려면 정규형 문자열(UUID#toString())과 입력이 같은지 다시 확인해야 한다
            return uuid.version() == UUID_VERSION_7 && uuid.toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
