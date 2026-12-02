package com.ject.user.api.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpsAuthenticationFilterTest {

    private static final String KEY = "ops-key-1234";

    @Test
    @DisplayName("키가 맞으면 다음으로 넘긴다")
    void passes() throws Exception {
        // given
        MockHttpServletRequest request = request(KEY);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        // when
        new OpsAuthenticationFilter(KEY).doFilter(request, response, chain);

        // then
        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    @DisplayName("키가 없거나 맞지 않으면 경로가 있다는 것도 알리지 않도록 빈 404로 답한다")
    void blocked() throws Exception {
        assertBlocked(new OpsAuthenticationFilter(KEY), request(null));
        assertBlocked(new OpsAuthenticationFilter(KEY), request("ops-key-wrong"));
        assertBlocked(new OpsAuthenticationFilter(KEY), request(""));
    }

    @Test
    @DisplayName("키를 설정하지 않았으면 빈 헤더로도 통과하지 못한다")
    void blockedWhenKeyIsNotSet() throws Exception {
        assertBlocked(new OpsAuthenticationFilter(""), request(""));
        assertBlocked(new OpsAuthenticationFilter(""), request(null));
    }

    private static void assertBlocked(OpsAuthenticationFilter filter, MockHttpServletRequest request)
            throws Exception {
        // given
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        // when
        filter.doFilter(request, response, chain);

        // then
        assertNull(chain.getRequest());
        assertEquals(404, response.getStatus());
        assertTrue(response.getContentAsString().isEmpty());
    }

    private static MockHttpServletRequest request(String key) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/ops/members/1/ban");
        if (key != null) {
            request.addHeader(OpsAuthenticationFilter.HEADER, key);
        }
        return request;
    }
}
