package com.ject.chat.application.service;

import com.ject.chat.application.port.ChatAccessTokenPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * STOMP CONNECT의 액세스 토큰을 {@link ChatAccessTokenPort}에 위임해 인증한다 (#187)
 */
@Service
@RequiredArgsConstructor
public class AuthenticateChatConnectionHandler {

    private final ChatAccessTokenPort chatAccessTokenPort;

    public Long authenticate(String accessToken) {
        return chatAccessTokenPort.authenticate(accessToken);
    }
}
