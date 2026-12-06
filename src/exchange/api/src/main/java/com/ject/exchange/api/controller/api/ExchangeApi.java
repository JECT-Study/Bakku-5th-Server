package com.ject.exchange.api.controller.api;

import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.response.ApiResponse;
import com.ject.exchange.api.dto.request.CompleteExchangeManuallyRequest;
import com.ject.exchange.api.dto.request.CreateExchangeRequest;
import com.ject.exchange.api.dto.request.NewItemRequest;
import com.ject.exchange.api.dto.response.CompleteExchangeManuallyResponse;
import com.ject.exchange.api.dto.response.ExchangeHistoryPageResponse;
import com.ject.exchange.api.dto.response.ExchangeResponse;
import com.ject.exchange.api.dto.response.ManualCompletionCandidateResponse;
import com.ject.exchange.domain.domain.history.ExchangeHistoryFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.List;

@Tag(name = "Exchange", description = "교환 요청 · 상세 · 새로 작성한 아이템 수정")
@RequestMapping("/api/v1/exchanges")
public interface ExchangeApi {

    @Operation(summary = "✅ E-1 교환 요청", description = "교환 요청 저장과 채팅방 생성을 한 번에 처리합니다. 응답의 chatRoomId로 바로 채팅방에 들어갑니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<ExchangeResponse> createExchange(@Parameter(hidden = true) @LoginMember Long memberId,
                                                 @Valid @RequestBody CreateExchangeRequest request);

    @Operation(summary = "✅ E-2 교환 상세", description = "채팅방 상단 고정 카드, 첫 메시지 아이템 카드, 아이템 상세, 입력칸 + 메뉴의 약속 잡기 · 취소 상태에 사용합니다.")
    @GetMapping("/{exchangeId}")
    ApiResponse<ExchangeResponse> getExchange(@Parameter(hidden = true) @LoginMember Long memberId,
                                              @PathVariable("exchangeId") Long exchangeId);

    @Operation(summary = "✅ E-3 새로 작성한 아이템 수정", description = "요청자가 새로 작성한 아이템을 수정합니다. 확정 약속이 있으면 수정할 수 없습니다.")
    @PutMapping("/{exchangeId}/new-item")
    ApiResponse<ExchangeResponse> updateNewItem(@Parameter(hidden = true) @LoginMember Long memberId,
                                                @PathVariable("exchangeId") Long exchangeId,
                                                @Valid @RequestBody NewItemRequest request);

    @Operation(summary = "✅ G-02-3 교환 완료로 바꾸기 후보 조회", description = "약속 없이 교환한 게시글 작성자가 선택할 수 있는 후보를 조회합니다. 대상 글의 ACTIVE 교환 중 요청자가 채팅방에 남아 있는 교환만 포함하며, 후보가 없으면 빈 배열입니다.")
    @GetMapping("/posts/{postId}/manual-completion-candidates")
    ApiResponse<List<ManualCompletionCandidateResponse>> getManualCompletionCandidates(
            @Parameter(hidden = true) @LoginMember Long memberId,
            @PathVariable("postId") Long postId);

    @Operation(summary = "✅ G-02-3 교환 완료로 바꾸기", description = "게시글 작성자가 후보 하나를 선택해 대상 글과 교환을 완료합니다. 같은 글에 걸린 진행 중인 약속 제안은 취소됩니다.")
    @PostMapping("/posts/{postId}/manual-completion")
    ApiResponse<CompleteExchangeManuallyResponse> completeExchangeManually(
            @Parameter(hidden = true) @LoginMember Long memberId,
            @PathVariable("postId") Long postId,
            @Valid @RequestBody CompleteExchangeManuallyRequest request);

    @Operation(summary = "✅ G-04-1 교환 내역 목록 조회", description = "로그인 회원이 게시했거나 요청한 완료 교환을 최신순으로 20개씩 조회합니다. 전체 · 교환 완료 · 못 함/취소 필터를 적용할 수 있습니다.")
    @GetMapping("/history")
    ApiResponse<ExchangeHistoryPageResponse> getExchangeHistory(
            @Parameter(hidden = true) @LoginMember Long memberId,
            @Parameter(description = "결과 필터. 기본 ALL")
            @RequestParam(value = "result", defaultValue = "ALL") ExchangeHistoryFilter result,
            @Parameter(description = "이전 응답의 nextCursor. 첫 요청은 생략")
            @RequestParam(value = "cursor", required = false) String cursor,
            @Parameter(description = "1~20, 기본 20")
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(20) Integer size);
}
