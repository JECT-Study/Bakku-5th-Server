package com.ject.user.application.service;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.AddedWishlistKeyword;
import com.ject.user.application.dto.WishlistKeywords;
import com.ject.user.application.dto.WishlistKeywords.WishlistKeywordItem;
import com.ject.user.application.port.WishlistKeywordNotificationPort;
import com.ject.user.application.port.WishlistKeywordRepository;
import com.ject.user.domain.domain.WishlistKeyword;
import com.ject.user.domain.exception.DuplicateWishlistKeywordException;
import com.ject.user.domain.exception.WishlistKeywordLimitException;
import com.ject.user.domain.exception.WishlistKeywordNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 위시리스트 키워드 등록 · 목록 · 삭제 (WL-1 ~ WL-3, A-06-1 · G-05-1).
 * 키워드에 맞는 글이 올라왔을 때 보내는 알림(G-05-2)은 출시 후라, 지금은 키워드만 모아 둔다.
 */
@Service
@Transactional(readOnly = true)
public class WishlistService {

    private final WishlistKeywordRepository wishlistKeywordRepository;
    private final WishlistKeywordNotificationPort wishlistKeywordNotificationPort;
    private final ServiceTime serviceTime;

    public WishlistService(WishlistKeywordRepository wishlistKeywordRepository,
                           WishlistKeywordNotificationPort wishlistKeywordNotificationPort,
                           ServiceTime serviceTime) {
        this.wishlistKeywordRepository = wishlistKeywordRepository;
        this.wishlistKeywordNotificationPort = wishlistKeywordNotificationPort;
        this.serviceTime = serviceTime;
    }

    /**
     * 등록 순서대로 준다. 키워드 알림 토글 상태도 함께 준다 (화면에 칩과 토글이 같이 있다).
     */
    public WishlistKeywords getKeywords(Long memberId) {
        List<WishlistKeywordItem> keywords = wishlistKeywordRepository.findAllByMemberId(memberId).stream()
                .map(keyword -> new WishlistKeywordItem(keyword.getId(), keyword.getKeyword()))
                .toList();
        return new WishlistKeywords(keywords, WishlistKeyword.MAX_COUNT,
                wishlistKeywordNotificationPort.isEnabled(memberId));
    }

    /**
     * 띄어쓰기 · 대소문자를 무시해 같은 키워드면 거절한다. 10개가 차 있으면 거절한다.
     *
     * @throws com.ject.user.domain.exception.InvalidWishlistKeywordException 2~20자가 아닐 때 (COMMON_001)
     * @throws WishlistKeywordLimitException     이미 10개일 때 (MEMBER_501)
     * @throws DuplicateWishlistKeywordException 이미 등록한 키워드일 때 (MEMBER_502)
     */
    @Transactional
    public AddedWishlistKeyword addKeyword(Long memberId, String keyword) {
        WishlistKeyword created = WishlistKeyword.create(memberId, keyword, serviceTime.now());
        if (wishlistKeywordRepository.existsByNormalized(memberId, created.getNormalized())) {
            throw new DuplicateWishlistKeywordException(keyword);
        }
        // 개수는 세어 보고 막는다. 혼자 쓰는 목록이라 같은 사람이 동시에 두 번 보내 11개가 되는 경우는 받아들인다
        if (wishlistKeywordRepository.countByMemberId(memberId) >= WishlistKeyword.MAX_COUNT) {
            throw new WishlistKeywordLimitException(memberId);
        }
        // 같은 키워드를 동시에 보내면 유니크 인덱스가 한 행만 남기고, 늦은 요청은 중복으로 돌려준다 (결정 C8)
        WishlistKeyword saved = wishlistKeywordRepository.saveIfAbsent(created)
                .orElseThrow(() -> new DuplicateWishlistKeywordException(keyword));
        return new AddedWishlistKeyword(saved.getId(), saved.getKeyword());
    }

    /**
     * 내 키워드만 지운다. 다른 회원의 키워드 id를 보내도 없는 키워드와 같이 본다.
     *
     * @throws WishlistKeywordNotFoundException 내 키워드가 아니거나 없을 때 (MEMBER_503)
     */
    @Transactional
    public void deleteKeyword(Long memberId, Long keywordId) {
        if (!wishlistKeywordRepository.delete(memberId, keywordId)) {
            throw new WishlistKeywordNotFoundException(keywordId);
        }
    }
}
