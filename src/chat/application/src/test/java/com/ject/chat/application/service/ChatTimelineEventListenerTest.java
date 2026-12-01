package com.ject.chat.application.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Tag("204-chat-card-system-message-realtime-publish")
class ChatTimelineEventListenerTest {

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-5")
    @DisplayName("모든 의미 이벤트는 원본 트랜잭션 커밋 뒤에만 chat 처리로 전달한다")
    void semanticEventHandlers_runAfterCommitWithoutFallback() {
        Method[] eventHandlers = Arrays.stream(ChatTimelineEventListener.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(TransactionalEventListener.class))
                .toArray(Method[]::new);

        assertEquals(8, eventHandlers.length);
        for (Method eventHandler : eventHandlers) {
            TransactionalEventListener annotation = eventHandler.getAnnotation(TransactionalEventListener.class);
            assertEquals(TransactionPhase.AFTER_COMMIT, annotation.phase());
            assertFalse(annotation.fallbackExecution());
        }
    }

    @Test
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-5")
    @DisplayName("커밋 뒤 타임라인 처리는 원본과 분리된 새 chat 트랜잭션에서 실행한다")
    void timelineMessageHandlers_startRequiresNewTransaction() {
        Method[] handlers = Arrays.stream(ChatTimelineMessageService.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Transactional.class))
                .toArray(Method[]::new);

        assertEquals(8, handlers.length);
        for (Method handler : handlers) {
            Transactional annotation = handler.getAnnotation(Transactional.class);
            assertEquals(Propagation.REQUIRES_NEW, annotation.propagation());
        }
    }
}
