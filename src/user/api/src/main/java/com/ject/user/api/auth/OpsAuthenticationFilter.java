package com.ject.user.api.auth;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.OpsAccess;
import com.ject.user.application.service.OpsAccessLogService;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 운영 전용 경로(/api/ops/**)를 공유 비밀값으로 지킨다. 회원 토큰이 아니라 X-Ops-Key 헤더를 본다.
 * 키가 설정되지 않았거나 맞지 않으면 경로가 있다는 것도 알리지 않도록 빈 404로 답한다.
 * <p>
 * 통과한 호출은 누가 무엇을 봤는지 기록한다 (PM 12/04). 운영자는 운영자별 키에 붙인 이름으로 알아내고,
 * 공용 키로 들어오면 식별할 수 없어 "공용"으로 남는다.
 */
public class OpsAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Ops-Key";

    private static final Logger log = LoggerFactory.getLogger(OpsAuthenticationFilter.class);

    private final List<KeyActor> keyActors = new ArrayList<>();
    private final OpsAccessLogService opsAccessLogService;
    private final ServiceTime serviceTime;

    public OpsAuthenticationFilter(Map<String, String> actorsByKey, OpsAccessLogService opsAccessLogService,
                                   ServiceTime serviceTime) {
        actorsByKey.forEach((key, actor) ->
                this.keyActors.add(new KeyActor(key.getBytes(StandardCharsets.UTF_8), actor)));
        this.opsAccessLogService = opsAccessLogService;
        this.serviceTime = serviceTime;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String actor = actorOf(request.getHeader(HEADER));
        if (actor == null) {
            // 키 값은 로그에 남기지 않는다
            log.warn("운영 전용 경로 키가 맞지 않아 막음. {} {}", request.getMethod(), request.getRequestURI());
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return;
        }
        Instant requestedAt = serviceTime.now();
        // 예외가 밖으로 나가면 컨테이너가 그 뒤에 500을 쓰므로, 응답 상태를 지금 읽으면 200으로 남는다
        int status = HttpStatus.INTERNAL_SERVER_ERROR.value();
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            record(actor, request, status, requestedAt);
        }
    }

    /**
     * 열람 기록이 없어도 이미 끝난 조치를 되돌릴 수는 없어, 실패는 로그로만 남긴다.
     */
    private void record(String actor, HttpServletRequest request, int status, Instant requestedAt) {
        try {
            opsAccessLogService.record(new OpsAccess(actor, request.getMethod(), request.getRequestURI(),
                    request.getQueryString(), status, requestedAt));
        } catch (RuntimeException e) {
            log.error("운영 전용 경로 열람 기록 실패. actor={}, {} {}", actor, request.getMethod(),
                    request.getRequestURI(), e);
        }
    }

    /**
     * 어떤 키로 들어왔는지로 운영자를 알아낸다. 설정된 키가 없으면 빈 헤더가 빈 키와 같아져 열리는 것을 막고,
     * 비교는 길이가 달라도 같은 비용으로 해 키를 추측할 틈을 줄인다.
     *
     * @return 운영자 이름, 맞는 키가 없으면 null
     */
    private String actorOf(String header) {
        if (header == null) {
            return null;
        }
        byte[] given = header.trim().getBytes(StandardCharsets.UTF_8);
        if (given.length == 0) {
            return null;
        }
        String matched = null;
        // 맞는 키를 찾아도 끝까지 돌려, 몇 번째에서 멈췄는지로 키를 추측할 틈을 주지 않는다
        for (KeyActor candidate : keyActors) {
            if (MessageDigest.isEqual(candidate.key(), given)) {
                matched = candidate.actor();
            }
        }
        return matched;
    }

    /**
     * 설정된 키 하나와 그 키를 쓰는 운영자 이름.
     */
    private record KeyActor(byte[] key, String actor) {
    }
}
