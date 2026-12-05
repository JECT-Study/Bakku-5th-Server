package com.ject.exchange.api.controller;

import com.ject.common.core.cqrs.command.CommandBus;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.image.ImageUrlResolver;
import com.ject.common.web.response.ApiResponse;
import com.ject.exchange.api.controller.api.ExchangeApi;
import com.ject.exchange.api.dto.request.CompleteExchangeManuallyRequest;
import com.ject.exchange.api.dto.request.CreateExchangeRequest;
import com.ject.exchange.api.dto.request.NewItemRequest;
import com.ject.exchange.api.dto.response.CompleteExchangeManuallyResponse;
import com.ject.exchange.api.dto.response.ExchangeHistoryPageResponse;
import com.ject.exchange.api.dto.response.ExchangeResponse;
import com.ject.exchange.api.dto.response.ManualCompletionCandidateResponse;
import com.ject.exchange.application.dto.command.UpdateNewItemCommand;
import com.ject.exchange.application.dto.dto.ExchangeHistoryPageResult;
import com.ject.exchange.application.dto.dto.ExchangeResult;
import com.ject.exchange.application.dto.dto.ManualCompletionCandidateResult;
import com.ject.exchange.application.dto.query.GetExchangeHistoryQuery;
import com.ject.exchange.application.dto.query.GetExchangeQuery;
import com.ject.exchange.application.dto.query.GetManualCompletionCandidatesQuery;
import com.ject.exchange.domain.domain.history.ExchangeHistoryFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ExchangeController implements ExchangeApi {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final ImageUrlResolver imageUrlResolver;

    @Override
    public ApiResponse<ExchangeResponse> createExchange(Long memberId, CreateExchangeRequest request) {
        Long exchangeId = commandBus.send(request.toCommand(memberId));
        ExchangeResult result = queryBus.send(GetExchangeQuery.builder()
                .exchangeId(exchangeId)
                .viewerId(memberId)
                .build());
        return ApiResponse.created(ExchangeResponse.from(result, imageUrlResolver));
    }

    @Override
    public ApiResponse<ExchangeResponse> getExchange(Long memberId, Long exchangeId) {
        ExchangeResult result = queryBus.send(GetExchangeQuery.builder()
                .exchangeId(exchangeId)
                .viewerId(memberId)
                .build());
        return ApiResponse.success(ExchangeResponse.from(result, imageUrlResolver));
    }

    @Override
    public ApiResponse<ExchangeResponse> updateNewItem(Long memberId, Long exchangeId, NewItemRequest request) {
        Long id = commandBus.send(new UpdateNewItemCommand(exchangeId, memberId, request.toNewItem()));
        ExchangeResult result = queryBus.send(GetExchangeQuery.builder().exchangeId(id).viewerId(memberId).build());
        return ApiResponse.success(ExchangeResponse.from(result, imageUrlResolver));
    }

    @Override
    public ApiResponse<List<ManualCompletionCandidateResponse>> getManualCompletionCandidates(Long memberId,
                                                                                               Long postId) {
        List<ManualCompletionCandidateResult> results = queryBus.send(GetManualCompletionCandidatesQuery.builder()
                .postId(postId)
                .viewerId(memberId)
                .build());
        return ApiResponse.success(results.stream()
                .map(result -> ManualCompletionCandidateResponse.from(result, imageUrlResolver))
                .toList());
    }

    @Override
    public ApiResponse<CompleteExchangeManuallyResponse> completeExchangeManually(Long memberId, Long postId,
                                                                                  CompleteExchangeManuallyRequest request) {
        Long exchangeId = commandBus.send(request.toCommand(postId, memberId));
        return ApiResponse.success(CompleteExchangeManuallyResponse.from(exchangeId));
    }

    @Override
    public ApiResponse<ExchangeHistoryPageResponse> getExchangeHistory(Long memberId, ExchangeHistoryFilter result,
                                                                        String cursor, Integer size) {
        ExchangeHistoryPageResult pageResult = queryBus.send(GetExchangeHistoryQuery.builder()
                .viewerId(memberId)
                .filter(result)
                .cursor(cursor)
                .size(size)
                .build());
        return ApiResponse.success(ExchangeHistoryPageResponse.from(pageResult));
    }
}
