package com.ject.user.api.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 운영 전용 경로(/api/ops/**)를 공유 비밀값으로 지킨다. 회원 토큰이 아니라 X-Ops-Key 헤더를 본다.
 * 키가 설정되지 않았거나 맞지 않으면 경로가 있다는 것도 알리지 않도록 빈 404로 답한다.
 */
public class OpsAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Ops-Key";

    private static final Logger log = LoggerFactory.getLogger(OpsAuthenticationFilter.class);

    private final byte[] apiKey;

    public OpsAuthenticationFilter(String apiKey) {
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!matches(request.getHeader(HEADER))) {
            // 키 값은 로그에 남기지 않는다
            log.warn("운영 전용 경로 키가 맞지 않아 막음. {} {}", request.getMethod(), request.getRequestURI());
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * 키를 설정하지 않았으면 아무 요청도 통과시키지 않는다. 빈 헤더가 빈 키와 같아져 열리는 것을 막는다.
     * 비교는 길이가 달라도 같은 비용으로 해 키를 추측할 틈을 줄인다.
     */
    private boolean matches(String header) {
        if (apiKey.length == 0 || header == null) {
            return false;
        }
        return MessageDigest.isEqual(apiKey, header.trim().getBytes(StandardCharsets.UTF_8));
    }
}
