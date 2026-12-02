package com.ject.user.api.controller;

import com.ject.common.web.response.ApiResponse;
import com.ject.user.api.dto.request.RestrictMemberRequest;
import com.ject.user.application.service.MemberOpsService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 운영자가 신고를 처리할 때 부르는 회원 조치 경로. 관리자 페이지(H)가 생기기 전까지 쓰는 임시 경로다 (PM 12/02).
 * X-Ops-Key 헤더로만 부를 수 있고({@link com.ject.user.api.auth.OpsAuthenticationFilter}), 문서에는 내보내지 않는다.
 */
@Hidden
@RestController
@RequestMapping("/api/ops/members")
public class OpsMemberController {

    private final MemberOpsService memberOpsService;

    public OpsMemberController(MemberOpsService memberOpsService) {
        this.memberOpsService = memberOpsService;
    }

    /**
     * 기간 이용 제한. 보기는 되고 게시글 작성 · 교환 요청 · 메시지 · 약속이 막힌다 (P-05-01).
     */
    @PostMapping("/{memberId}/restriction")
    public ApiResponse<Void> restrict(@PathVariable("memberId") Long memberId,
                                      @Valid @RequestBody RestrictMemberRequest request) {
        memberOpsService.restrict(memberId, request.until().toInstant());
        return ApiResponse.success(null);
    }

    /**
     * 영구 정지. 다음 요청부터 로그인할 수 없고 리프레시 토큰도 지운다 (A-03-1).
     */
    @PostMapping("/{memberId}/ban")
    public ApiResponse<Void> ban(@PathVariable("memberId") Long memberId) {
        memberOpsService.ban(memberId);
        return ApiResponse.success(null);
    }

    /**
     * 기간 이용 제한 · 영구 정지 해제.
     */
    @DeleteMapping("/{memberId}/restriction")
    public ApiResponse<Void> liftRestriction(@PathVariable("memberId") Long memberId) {
        memberOpsService.liftRestriction(memberId);
        return ApiResponse.success(null);
    }
}
