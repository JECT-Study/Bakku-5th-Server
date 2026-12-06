package com.ject.user.api.controller;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.response.ApiResponse;
import com.ject.user.api.dto.request.ConfirmNoShowRequest;
import com.ject.user.api.dto.request.RestrictMemberRequest;
import com.ject.user.api.dto.response.OpsMemberStateResponse;
import com.ject.user.application.service.MemberOpsService;
import com.ject.user.application.service.MemberStateOpsService;
import com.ject.user.application.service.NoShowOpsService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
    private final MemberStateOpsService memberStateOpsService;
    private final NoShowOpsService noShowOpsService;
    private final ServiceTime serviceTime;

    public OpsMemberController(MemberOpsService memberOpsService, MemberStateOpsService memberStateOpsService,
                               NoShowOpsService noShowOpsService, ServiceTime serviceTime) {
        this.memberOpsService = memberOpsService;
        this.memberStateOpsService = memberStateOpsService;
        this.noShowOpsService = noShowOpsService;
        this.serviceTime = serviceTime;
    }

    /**
     * 조치를 판단할 때 보는 회원 상태. 경고 누적 · 제한 여부 · 노쇼를 한 번에 본다.
     */
    @GetMapping("/{memberId}")
    public ApiResponse<OpsMemberStateResponse> getState(@PathVariable("memberId") Long memberId) {
        return ApiResponse.success(OpsMemberStateResponse.from(memberStateOpsService.getState(memberId), serviceTime));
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
     * 노쇼 인정. 매너 지표를 10 내리고 90일 안에 2회면 7일 · 3회면 30일 이용을 제한한다 (F-06-1, P-05-02).
     * 같은 약속을 다시 인정해도 더 깎이지 않는다.
     */
    @PostMapping("/{memberId}/no-show")
    public ApiResponse<Void> confirmNoShow(@PathVariable("memberId") Long memberId,
                                           @Valid @RequestBody ConfirmNoShowRequest request) {
        noShowOpsService.confirm(memberId, request.appointmentId(), request.memo());
        return ApiResponse.success(null);
    }

    /**
     * 노쇼 인정 취소. 이의 제기가 받아들여졌을 때 매너 지표를 되돌린다 (H-03-1).
     * 이용 제한은 함께 풀지 않으므로 필요하면 제한 해제를 따로 부른다.
     */
    @DeleteMapping("/{memberId}/no-show/{noShowId}")
    public ApiResponse<Void> cancelNoShow(@PathVariable("memberId") Long memberId,
                                          @PathVariable("noShowId") Long noShowId) {
        noShowOpsService.cancel(memberId, noShowId);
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
