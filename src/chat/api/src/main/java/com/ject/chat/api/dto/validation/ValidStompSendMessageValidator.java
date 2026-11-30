package com.ject.chat.api.dto.validation;

import com.ject.chat.api.dto.request.ChatMessageStompRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ValidStompSendMessageValidator
        implements ConstraintValidator<ValidStompSendMessage, ChatMessageStompRequest> {

    private static final int TEXT_MIN_LENGTH = 1;
    private static final int TEXT_MAX_LENGTH = 1000;
    private static final int IMAGE_MIN_COUNT = 1;
    private static final int IMAGE_MAX_COUNT = 5;

    @Override
    public boolean isValid(ChatMessageStompRequest request, ConstraintValidatorContext context) {
        // type이 없으면 @NotNull이 알린다
        if (request == null || request.type() == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        return switch (request.type()) {
            case TEXT -> validateText(request, context);
            case IMAGE -> validateImage(request, context);
            case PLACE -> validatePlace(request, context);
            case SYSTEM, CARD -> true;
        };
    }

    private boolean validateText(ChatMessageStompRequest request, ConstraintValidatorContext context) {
        boolean valid = true;
        String text = request.text();
        if (text == null || text.isBlank() || text.length() < TEXT_MIN_LENGTH || text.length() > TEXT_MAX_LENGTH) {
            valid = reject(context, "text", "text는 공백이 아닌 1~1,000자여야 합니다.");
        }
        if (request.imageKeys() != null) {
            valid = reject(context, "imageKeys", "TEXT 메시지는 imageKeys를 보낼 수 없습니다.") && valid;
        }
        if (request.place() != null) {
            valid = reject(context, "place", "TEXT 메시지는 place를 보낼 수 없습니다.") && valid;
        }
        return valid;
    }

    private boolean validateImage(ChatMessageStompRequest request, ConstraintValidatorContext context) {
        boolean valid = true;
        List<String> imageKeys = request.imageKeys();
        if (imageKeys == null || imageKeys.size() < IMAGE_MIN_COUNT || imageKeys.size() > IMAGE_MAX_COUNT) {
            valid = reject(context, "imageKeys", "imageKeys는 1~5개여야 합니다.");
        } else if (hasBlank(imageKeys)) {
            valid = reject(context, "imageKeys", "imageKeys는 공백일 수 없습니다.");
        } else if (hasDuplicate(imageKeys)) {
            valid = reject(context, "imageKeys", "imageKeys에 중복된 key가 있습니다.");
        }
        if (request.text() != null) {
            valid = reject(context, "text", "IMAGE 메시지는 text를 보낼 수 없습니다.") && valid;
        }
        if (request.place() != null) {
            valid = reject(context, "place", "IMAGE 메시지는 place를 보낼 수 없습니다.") && valid;
        }
        return valid;
    }

    private boolean validatePlace(ChatMessageStompRequest request, ConstraintValidatorContext context) {
        boolean valid = true;
        if (request.place() == null) {
            valid = reject(context, "place", "PLACE 메시지는 place가 필요합니다.");
        }
        if (request.text() != null) {
            valid = reject(context, "text", "PLACE 메시지는 text를 보낼 수 없습니다.") && valid;
        }
        if (request.imageKeys() != null) {
            valid = reject(context, "imageKeys", "PLACE 메시지는 imageKeys를 보낼 수 없습니다.") && valid;
        }
        return valid;
    }

    private static boolean hasBlank(List<String> imageKeys) {
        return imageKeys.stream().anyMatch(key -> key == null || key.isBlank());
    }

    private static boolean hasDuplicate(List<String> imageKeys) {
        Set<String> distinct = new HashSet<>(imageKeys);
        return distinct.size() != imageKeys.size();
    }

    /**
     * 위반을 해당 필드에 붙여 ChatCommandErrorResponse.errors[].field에 필드 이름이 나가게 한다
     */
    private static boolean reject(ConstraintValidatorContext context, String field, String message) {
        context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode(field)
                .addConstraintViolation();
        return false;
    }
}
