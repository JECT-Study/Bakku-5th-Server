package com.ject.user.api.controller;

import com.ject.common.web.response.ApiResponse;
import com.ject.user.api.controller.api.WishlistApi;
import com.ject.user.api.dto.request.WishlistKeywordRequest;
import com.ject.user.api.dto.response.WishlistKeywordCreateResponse;
import com.ject.user.api.dto.response.WishlistKeywordListResponse;
import com.ject.user.api.dto.response.WishlistKeywordResponse;
import com.ject.user.application.dto.AddedWishlistKeyword;
import com.ject.user.application.dto.WishlistKeywords;
import com.ject.user.application.service.WishlistService;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class WishlistController implements WishlistApi {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @Override
    public ApiResponse<WishlistKeywordListResponse> getKeywords(Long memberId) {
        WishlistKeywords keywords = wishlistService.getKeywords(memberId);
        List<WishlistKeywordResponse> content = keywords.keywords().stream()
                .map(keyword -> new WishlistKeywordResponse(keyword.keywordId(), keyword.keyword()))
                .toList();
        return ApiResponse.success(new WishlistKeywordListResponse(content, keywords.maxCount(),
                keywords.notificationEnabled()));
    }

    @Override
    public ApiResponse<WishlistKeywordCreateResponse> addKeyword(Long memberId, WishlistKeywordRequest request) {
        AddedWishlistKeyword added = wishlistService.addKeyword(memberId, request.keyword());
        // 금지어 경고는 금지어 목록(A-05-2)이 출시 후라 아직 걸러낼 목록이 없다
        return ApiResponse.created(new WishlistKeywordCreateResponse(added.keywordId(), added.keyword(), false));
    }

    @Override
    public ApiResponse<Void> deleteKeyword(Long memberId, Long keywordId) {
        wishlistService.deleteKeyword(memberId, keywordId);
        return ApiResponse.success(null);
    }
}
