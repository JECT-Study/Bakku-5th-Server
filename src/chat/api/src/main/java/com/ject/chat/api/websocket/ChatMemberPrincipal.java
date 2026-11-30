package com.ject.chat.api.websocket;

import java.security.Principal;

/**
 * 인증된 회원 id만 담는 WebSocket Principal. 클라이언트가 보낸 회원 id 계열 헤더는 신원 판정에 쓰지 않는다 (#187)
 */
public record ChatMemberPrincipal(Long memberId) implements Principal {

    @Override
    public String getName() {
        return memberId.toString();
    }
}
