package com.ject.user.application.query;

/**
 * 다른 BC가 액세스 토큰만으로 회원을 인증하는 좁은 계약. REST 인증과 같은 서명·만료·회원 상태 판정을 재사용한다 (#187).
 */
public interface AccessTokenAuthenticationQuery {

    /**
     * @return 인증된 회원 id
     * @throws com.ject.user.application.exception.InvalidAccessTokenException 토큰 만료·위조 (AUTH_002, AUTH_003)
     * @throws com.ject.user.domain.exception.MemberNotFoundException           없는 회원·탈퇴 회원 (MEMBER_201)
     * @throws com.ject.user.domain.exception.MemberBannedException             영구 정지 회원 (MEMBER_003)
     */
    Long authenticate(String accessToken);
}
