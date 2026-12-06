package com.ject.user.api.auth;

import com.ject.common.core.time.ServiceTime;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import com.ject.user.application.dto.OpsAccess;
import com.ject.user.application.dto.OpsAccessPage;
import com.ject.user.application.port.OpsAccessLogRepository;
import com.ject.user.application.service.OpsAccessLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpsAuthenticationFilterTest {

    private static final String KEY = "ops-key-1234";
    private static final String OTHER_KEY = "ops-key-5678";
    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");
    private static final ServiceTime SERVICE_TIME = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));

    private List<OpsAccess> recorded;
    private OpsAccessLogService logService;

    @BeforeEach
    void setUp() {
        recorded = new ArrayList<>();
        logService = new OpsAccessLogService(new FakeOpsAccessLogRepository(recorded::add));
    }

    @Test
    @DisplayName("키가 맞으면 다음으로 넘기고, 어떤 키로 들어왔는지로 운영자를 남긴다")
    void passes() throws Exception {
        // given
        MockHttpServletRequest request = request(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        // when
        filter(Map.of(KEY, "채영", OTHER_KEY, "수민")).doFilter(request, response, chain);

        // then
        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
        assertEquals(1, recorded.size());
        OpsAccess access = recorded.getFirst();
        assertEquals("채영", access.actor());
        assertEquals("POST", access.method());
        assertEquals("/api/ops/members/1/ban", access.path());
        assertEquals(200, access.status());
        assertEquals(NOW, access.requestedAt());
    }

    @Test
    @DisplayName("질의 문자열까지 남겨 무엇을 봤는지 알 수 있다")
    void recordsQueryString() throws Exception {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/ops/reports");
        request.setQueryString("status=PENDING&size=20");
        request.addHeader(OpsAuthenticationFilter.HEADER, KEY);

        // when
        filter(Map.of(KEY, "채영")).doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        // then
        assertEquals("status=PENDING&size=20", recorded.getFirst().query());
    }

    @Test
    @DisplayName("키가 없거나 맞지 않으면 빈 404로 답하고 기록도 남기지 않는다")
    void blocked() throws Exception {
        assertBlocked(request(null));
        assertBlocked(request("ops-key-wrong"));
        assertBlocked(request(""));
    }

    @Test
    @DisplayName("키를 설정하지 않았으면 빈 헤더로도 통과하지 못한다")
    void blockedWhenKeyIsNotSet() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(Map.of()).doFilter(request(""), response, chain);

        assertNull(chain.getRequest());
        assertEquals(404, response.getStatus());
    }

    @Test
    @DisplayName("처리가 예외로 끝나면 컨테이너가 쓸 500으로 남긴다")
    void recordsServerErrorWhenHandlerThrows() {
        // given
        MockHttpServletRequest request = request(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain throwing = (req, res) -> {
            throw new ServletException("처리 실패");
        };

        // when
        assertThrows(ServletException.class,
                () -> filter(Map.of(KEY, "채영")).doFilter(request, response, throwing));

        // then
        assertEquals(500, recorded.getFirst().status());
    }

    @Test
    @DisplayName("기록에 실패해도 운영 조치는 그대로 통과시킨다")
    void recordFailureDoesNotBlock() throws Exception {
        // given
        OpsAccessLogService failing = new OpsAccessLogService(new FakeOpsAccessLogRepository(access -> {
            throw new IllegalStateException("기록 실패");
        }));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        // when
        new OpsAuthenticationFilter(Map.of(KEY, "채영"), failing, SERVICE_TIME)
                .doFilter(request(KEY), response, chain);

        // then
        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    private void assertBlocked(MockHttpServletRequest request) throws Exception {
        // given
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        // when
        filter(Map.of(KEY, "채영")).doFilter(request, response, chain);

        // then
        assertNull(chain.getRequest());
        assertEquals(404, response.getStatus());
        assertTrue(response.getContentAsString().isEmpty());
        assertTrue(recorded.isEmpty());
    }

    private OpsAuthenticationFilter filter(Map<String, String> actorsByKey) {
        return new OpsAuthenticationFilter(actorsByKey, logService, SERVICE_TIME);
    }

    private static MockHttpServletRequest request(String key) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/ops/members/1/ban");
        if (key != null) {
            request.addHeader(OpsAuthenticationFilter.HEADER, key);
        }
        return request;
    }

    /**
     * 기록만 쓰므로 조회는 쓰지 않는다.
     */
    private record FakeOpsAccessLogRepository(Consumer<OpsAccess> onSave) implements OpsAccessLogRepository {

        @Override
        public void save(OpsAccess access) {
            onSave.accept(access);
        }

        @Override
        public List<OpsAccessPage.OpsAccessItem> findPage(String actor, Long cursorId, int size) {
            throw new UnsupportedOperationException();
        }
    }
}
