package com.ject.post.api.controller;

import com.ject.post.api.exception.PostExceptionHandler;
import com.ject.post.application.contract.PostOperatorDeletion;
import com.ject.post.application.contract.PostOperatorDeletionRejectedException;
import com.ject.post.application.contract.PostOperatorDeletionRejectedException.Reason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpsPostControllerTest {

    private StubPostOperatorDeletion postOperatorDeletion;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        postOperatorDeletion = new StubPostOperatorDeletion();
        mockMvc = MockMvcBuilders.standaloneSetup(new OpsPostController(postOperatorDeletion))
                .setControllerAdvice(new PostExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("운영자가 교환글을 지우면 그 글만 삭제를 맡긴다")
    void delete() throws Exception {
        // given · when
        mockMvc.perform(post("/api/ops/posts/11/delete"))
                // then
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        assertEquals(List.of(11L), postOperatorDeletion.deleted);
    }

    @Test
    @DisplayName("없는 글 · 이미 지운 글은 POST_001")
    void delete_notFound() throws Exception {
        // given
        postOperatorDeletion.reason = Reason.NOT_FOUND;

        // when & then
        mockMvc.perform(post("/api/ops/posts/11/delete"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_001"));
    }

    @Test
    @DisplayName("교환이 완료된 글은 POST_008")
    void delete_invalidStatus() throws Exception {
        // given
        postOperatorDeletion.reason = Reason.INVALID_STATUS;

        // when & then
        mockMvc.perform(post("/api/ops/posts/11/delete"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("POST_008"));
    }

    @Test
    @DisplayName("같은 글을 동시에 바꿨으면 POST_007")
    void delete_conflict() throws Exception {
        // given
        postOperatorDeletion.reason = Reason.CONFLICT;

        // when & then
        mockMvc.perform(post("/api/ops/posts/11/delete"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("POST_007"));
    }

    private static final class StubPostOperatorDeletion implements PostOperatorDeletion {

        private final List<Long> deleted = new ArrayList<>();
        private Reason reason;

        @Override
        public void deleteByOperator(Long postId) {
            if (reason != null) {
                throw new PostOperatorDeletionRejectedException(postId, reason, null);
            }
            deleted.add(postId);
        }
    }
}
