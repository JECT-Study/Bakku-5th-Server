package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.port.ChatAccessTokenPort;
import com.ject.user.application.query.AccessTokenAuthenticationQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * user BC의 좁은 인증 Query를 chat의 액세스 토큰 Port로 연결한다 (#187)
 */
@Component
@RequiredArgsConstructor
public class ChatAccessTokenAdapter implements ChatAccessTokenPort {

    private final AccessTokenAuthenticationQuery accessTokenAuthenticationQuery;

    @Override
    public Long authenticate(String accessToken) {
        return accessTokenAuthenticationQuery.authenticate(accessToken);
    }
}
