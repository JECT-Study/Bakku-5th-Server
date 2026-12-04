package com.ject.post.api.controller;

import com.ject.common.web.response.ApiResponse;
import com.ject.post.application.contract.PostOperatorDeletion;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 운영자가 신고된 교환글을 지우는 경로. 관리자 페이지(H-02-1)가 생기기 전까지 쓰는 임시 경로다 (PM 12/02).
 * X-Ops-Key 헤더로만 부를 수 있고(user api의 OpsAuthenticationFilter가 {@code /api/ops/*}를 지킨다),
 * 문서에는 내보내지 않는다.
 */
@Hidden
@RestController
@RequestMapping("/api/ops/posts")
public class OpsPostController {

    private final PostOperatorDeletion postOperatorDeletion;

    public OpsPostController(PostOperatorDeletion postOperatorDeletion) {
        this.postOperatorDeletion = postOperatorDeletion;
    }

    /**
     * 교환글 1건을 지운다. 작성자 확인은 하지 않고, 교환 가능 · 예약중만 지운다.
     * 교환이 완료된 글은 거절한다 (PM 12/02). 예약중 글은 약속이 함께 취소된다.
     * <p>
     * 지우지 못하면 게시글 에러 코드가 그대로 나간다. 없는 글 · 이미 지운 글은 POST_001,
     * 교환 완료된 글은 POST_008, 같은 글을 동시에 바꿨으면 POST_007이다.
     */
    @PostMapping("/{postId}/delete")
    public ApiResponse<Void> delete(@PathVariable("postId") Long postId) {
        postOperatorDeletion.deleteByOperator(postId);
        return ApiResponse.success(null);
    }
}
