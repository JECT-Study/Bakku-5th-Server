package com.ject.chat.application.port;

/**
 * user BC의 액세스 토큰 인증을 호출하는 Port (#187 STOMP CONNECT 인증)
 */
public interface ChatAccessTokenPort {

    /**
     * @return 인증된 회원 id
     */
    Long authenticate(String accessToken);
}
