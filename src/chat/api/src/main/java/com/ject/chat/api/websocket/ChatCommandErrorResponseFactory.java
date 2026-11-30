package com.ject.chat.api.websocket;

import com.ject.common.core.exception.CommonErrorCode;
import com.ject.common.core.exception.DomainException;
import com.ject.common.core.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.handler.invocation.MethodArgumentResolutionException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.validation.FieldError;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SEND 명령 실패를 {@link ChatCommandErrorResponse} 계약으로 바꾼다 (#198, AC-9 · AC-10)
 */
@Component
@RequiredArgsConstructor
public class ChatCommandErrorResponseFactory {

    private static final Logger log = LoggerFactory.getLogger(ChatCommandErrorResponseFactory.class);
    private static final int UUID_VERSION_7 = 7;

    private final ChatEventMetadataFactory chatEventMetadataFactory;
    private final JsonMapper jsonMapper;

    public ChatCommandErrorResponse from(Message<?> message, Exception exception) {
        String requestId = resolveRequestId(message);
        String destination = destinationOf(message);
        OffsetDateTime occurredAt = chatEventMetadataFactory.occurredAt();

        Throwable classifiable = classifiableCauseOf(exception);
        if (classifiable == null) {
            log.error("STOMP SEND 처리 중 예상하지 못한 예외가 발생했다", sanitizedForLogging(exception));
            return response(requestId, destination, occurredAt, CommonErrorCode.INTERNAL_ERROR, List.of());
        }

        return switch (classifiable) {
            case DomainException domainException ->
                    response(requestId, destination, occurredAt, domainException.getErrorCode(), List.of());
            case MethodArgumentNotValidException validationException -> response(requestId, destination, occurredAt,
                    CommonErrorCode.INVALID_INPUT, fieldErrorsOf(validationException));
            case MethodArgumentResolutionException resolutionException ->
                    response(requestId, destination, occurredAt, CommonErrorCode.INVALID_INPUT, List.of());
            case MessageConversionException conversionException ->
                    response(requestId, destination, occurredAt, CommonErrorCode.UNREADABLE_BODY, List.of());
            default -> throw new IllegalStateException("분류 가능한 예외만 전달되어야 합니다.");
        };
    }

    /**
     * 메시징 wrapper(예: MessageDeliveryException)가 감싼 cause chain에서 분류 가능한 예외
     * (DomainException · MethodArgumentNotValidException · MethodArgumentResolutionException ·
     * MessageConversionException) 중 가장 바깥쪽을 찾아 원래 분류를 보존한다. 직접 던져진 예외도 깊이 0에서
     * 바로 찾힌다
     */
    private static Throwable classifiableCauseOf(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof DomainException || current instanceof MethodArgumentNotValidException
                    || current instanceof MethodArgumentResolutionException
                    || current instanceof MessageConversionException) {
                return current;
            }
            current = current.getCause();
        }
        return null;
    }

    private static ChatCommandErrorResponse response(String requestId, String destination, OffsetDateTime occurredAt,
                                                       ErrorCode errorCode, List<ChatCommandFieldError> errors) {
        return new ChatCommandErrorResponse(requestId, destination, errorCode.getCode(), errorCode.getStatus(),
                errorCode.getMessage(), isRetryable(errorCode), occurredAt, errors);
    }

    /**
     * COMMON_003(요청 과다) · COMMON_004(멱등 처리 중) · INTERNAL_001(예상 밖 오류)만 재시도 가능하다
     */
    private static boolean isRetryable(ErrorCode errorCode) {
        return errorCode == CommonErrorCode.TOO_MANY_REQUESTS
                || errorCode == CommonErrorCode.IDEMPOTENCY_IN_PROGRESS
                || errorCode == CommonErrorCode.INTERNAL_ERROR;
    }

    private static List<ChatCommandFieldError> fieldErrorsOf(MethodArgumentNotValidException exception) {
        return exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ChatCommandFieldError(error.getField(), fieldMessageOf(error)))
                .toList();
    }

    private static String fieldMessageOf(FieldError error) {
        return error.getDefaultMessage();
    }

    private static String destinationOf(Message<?> message) {
        return SimpMessageHeaderAccessor.wrap(message).getDestination();
    }

    /**
     * 입력 JSON에서 유효한 UUID v7 requestId를 읽을 수 있으면 그대로 돌려주고, 읽을 수 없으면(역직렬화 실패 ·
     * 필드 없음 · 형식 오류) 서버가 새 UUID v7을 만들어 계약 형식을 유지한다 (D-4)
     */
    private String resolveRequestId(Message<?> message) {
        String fromPayload = requestIdFromPayload(message);
        return isValidUuidV7(fromPayload) ? fromPayload : chatEventMetadataFactory.newUuidV7();
    }

    private String requestIdFromPayload(Message<?> message) {
        if (!(message.getPayload() instanceof byte[] bytes)) {
            return null;
        }
        try {
            Map<?, ?> raw = jsonMapper.readValue(bytes, Map.class);
            Object requestId = raw.get("requestId");
            return requestId instanceof String s ? s : null;
        } catch (RuntimeException e) {
            // 원문 JSON이 깨졌거나 Map으로 읽을 수 없으면 requestId를 복구할 수 없다
            return null;
        }
    }

    private static boolean isValidUuidV7(String value) {
        if (value == null) {
            return false;
        }
        try {
            UUID uuid = UUID.fromString(value);
            return uuid.version() == UUID_VERSION_7 && uuid.toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 원문 message·cause에 토큰·헤더 값이 섞여 있을 수 있어, 로그에는 예외 타입과 StackTraceElement만 남긴다
     */
    private static Throwable sanitizedForLogging(Throwable throwable) {
        Throwable sanitized = new Throwable(throwable.getClass().getName());
        sanitized.setStackTrace(throwable.getStackTrace());
        return sanitized;
    }
}
