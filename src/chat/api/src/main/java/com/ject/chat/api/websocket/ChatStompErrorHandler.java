package com.ject.chat.api.websocket;

import com.ject.common.core.exception.CommonErrorCode;
import com.ject.common.core.exception.DomainException;
import com.ject.common.core.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

/**
 * DomainException의 code·status·message를 STOMP ERROR frame으로 변환한다 (#187)
 */
@Component
@RequiredArgsConstructor
public class ChatStompErrorHandler extends StompSubProtocolErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatStompErrorHandler.class);

    /**
     * JSON 직렬화 자체가 실패했을 때 쓰는 고정 응답. 원래 예외 내용을 담지 않는다
     */
    private static final byte[] FALLBACK_PAYLOAD =
            "{\"code\":\"INTERNAL_001\",\"message\":\"서버 내부 오류가 발생했습니다.\"}".getBytes(StandardCharsets.UTF_8);

    private final JsonMapper jsonMapper;

    @Override
    public Message<byte[]> handleClientMessageProcessingError(Message<byte[]> clientMessage, Throwable ex) {
        DomainException domainException = domainExceptionOf(ex);
        ErrorCode errorCode = domainException != null ? domainException.getErrorCode() : CommonErrorCode.INTERNAL_ERROR;
        // 사용자 지정 message(DomainException 생성자의 두 번째 인자)는 토큰 등 원문을 담을 수 있어 쓰지 않고,
        // 항상 승인된 ErrorCode 메시지만 노출한다
        String message = errorCode.getMessage();
        if (domainException == null) {
            log.error("STOMP 메시지 처리 중 예상하지 못한 예외가 발생했다", sanitizedForLogging(ex));
        }

        byte[] payload;
        try {
            payload = jsonMapper.writeValueAsBytes(new ChatStompErrorResponse(errorCode.getCode(), message));
        } catch (JacksonException e) {
            log.error("STOMP ERROR frame body 직렬화에 실패했다", sanitizedForLogging(e));
            // header와 body가 서로 다른 오류를 가리키지 않도록 둘 다 INTERNAL_001로 되돌린다
            errorCode = CommonErrorCode.INTERNAL_ERROR;
            message = errorCode.getMessage();
            payload = FALLBACK_PAYLOAD;
        }

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.ERROR);
        accessor.setMessage(message);
        accessor.setContentType(MimeTypeUtils.APPLICATION_JSON);
        accessor.setNativeHeader("code", errorCode.getCode());
        accessor.setNativeHeader("status", String.valueOf(errorCode.getStatus()));
        accessor.setLeaveMutable(true);

        return MessageBuilder.createMessage(payload, accessor.getMessageHeaders());
    }

    private static DomainException domainExceptionOf(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof DomainException domainException) {
                return domainException;
            }
            current = current.getCause();
        }
        return null;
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
