package com.ject.chat.application.service;

import com.ject.chat.application.port.ChatAccessTokenPort;
import com.ject.common.core.exception.CommonErrorCode;
import com.ject.common.core.exception.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthenticateChatConnectionHandlerTest {

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-2")
    @Tag("AC:187-chat-stomp-connection:AC-11")
    @DisplayName("CONNECT 토큰을 Port에 정확히 한 번 전달하고 인증 회원 ID를 반환한다")
    void authenticate_delegatesTokenOnceAndReturnsMemberId() {
        FakeChatAccessTokenPort port = new FakeChatAccessTokenPort();
        port.memberId = 101L;
        AuthenticateChatConnectionHandler handler = new AuthenticateChatConnectionHandler(port);

        Long result = handler.authenticate("access-token");

        assertEquals(101L, result);
        assertEquals("access-token", port.receivedToken);
        assertEquals(1, port.invocationCount);
    }

    @Test
    @Tag("187-chat-stomp-connection")
    @Tag("AC:187-chat-stomp-connection:AC-3")
    @Tag("AC:187-chat-stomp-connection:AC-5")
    @DisplayName("Port의 인증 오류를 다른 오류로 바꾸거나 삼키지 않는다")
    void authenticate_preservesAuthenticationFailure() {
        FakeChatAccessTokenPort port = new FakeChatAccessTokenPort();
        TestDomainException failure = new TestDomainException();
        port.failure = failure;
        AuthenticateChatConnectionHandler handler = new AuthenticateChatConnectionHandler(port);

        DomainException thrown = assertThrows(DomainException.class,
                () -> handler.authenticate("expired-token"));

        assertSame(failure, thrown);
        assertEquals(1, port.invocationCount);
    }

    private static final class FakeChatAccessTokenPort implements ChatAccessTokenPort {
        private Long memberId;
        private RuntimeException failure;
        private String receivedToken;
        private int invocationCount;

        @Override
        public Long authenticate(String accessToken) {
            receivedToken = accessToken;
            invocationCount++;
            if (failure != null) {
                throw failure;
            }
            return memberId;
        }
    }

    private static final class TestDomainException extends DomainException {
        private TestDomainException() {
            super(CommonErrorCode.TOKEN_EXPIRED);
        }
    }
}
