package com.ject.user.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.AddedWishlistKeyword;
import com.ject.user.application.dto.WishlistKeywords;
import com.ject.user.application.service.WishlistService;
import com.ject.user.domain.exception.DuplicateWishlistKeywordException;
import com.ject.user.domain.exception.InvalidWishlistKeywordException;
import com.ject.user.domain.exception.WishlistKeywordLimitException;
import com.ject.user.domain.exception.WishlistKeywordNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WishlistServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");
    private static final Long ME = 7L;

    private FakeWishlistKeywordRepository wishlistKeywordRepository;
    private boolean keywordNotificationEnabled;
    private WishlistService wishlistService;

    @BeforeEach
    void setUp() {
        wishlistKeywordRepository = new FakeWishlistKeywordRepository();
        keywordNotificationEnabled = true;
        wishlistService = new WishlistService(wishlistKeywordRepository, memberId -> keywordNotificationEnabled,
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
    }

    @Test
    @DisplayName("WL-1 등록 순서대로 키워드와 최대 개수 · 알림 토글을 준다")
    void getKeywords() {
        // given
        wishlistService.addKeyword(ME, "치이카와");
        wishlistService.addKeyword(ME, "우사기");
        keywordNotificationEnabled = false;

        // when
        WishlistKeywords keywords = wishlistService.getKeywords(ME);

        // then
        assertEquals(2, keywords.keywords().size());
        assertEquals("치이카와", keywords.keywords().get(0).keyword());
        assertEquals("우사기", keywords.keywords().get(1).keyword());
        assertEquals(10, keywords.maxCount());
        assertFalse(keywords.notificationEnabled());
    }

    @Test
    @DisplayName("WL-1 등록한 키워드가 없으면 빈 목록을 준다")
    void getKeywords_empty() {
        // given · when
        WishlistKeywords keywords = wishlistService.getKeywords(ME);

        // then
        assertTrue(keywords.keywords().isEmpty());
        assertTrue(keywords.notificationEnabled());
    }

    @Test
    @DisplayName("WL-2 키워드를 추가하면 id와 입력한 그대로의 키워드를 준다")
    void addKeyword() {
        // given · when
        AddedWishlistKeyword added = wishlistService.addKeyword(ME, "Chiikawa 인형");

        // then
        assertEquals(1L, added.keywordId());
        assertEquals("Chiikawa 인형", added.keyword());
    }

    @Test
    @DisplayName("WL-2 띄어쓰기 · 대소문자만 다른 키워드는 중복")
    void addKeyword_duplicateIgnoringSpaceAndCase() {
        // given
        wishlistService.addKeyword(ME, "Chiikawa 인형");

        // when · then
        assertThrows(DuplicateWishlistKeywordException.class,
                () -> wishlistService.addKeyword(ME, "chiikawa인형"));
    }

    @Test
    @DisplayName("WL-2 다른 회원이 같은 키워드를 쓰는 것은 중복이 아니다")
    void addKeyword_otherMemberSameKeyword() {
        // given
        wishlistService.addKeyword(ME, "치이카와");

        // when
        AddedWishlistKeyword added = wishlistService.addKeyword(8L, "치이카와");

        // then
        assertEquals("치이카와", added.keyword());
    }

    @Test
    @DisplayName("WL-2 11개째를 추가하면 MEMBER_501")
    void addKeyword_overLimit() {
        // given
        for (int i = 1; i <= 10; i++) {
            wishlistService.addKeyword(ME, "키워드" + i);
        }

        // when · then
        assertThrows(WishlistKeywordLimitException.class, () -> wishlistService.addKeyword(ME, "키워드11"));
    }

    @Test
    @DisplayName("WL-2 2자 미만이면 형식 오류")
    void addKeyword_tooShort() {
        // given · when · then
        assertThrows(InvalidWishlistKeywordException.class, () -> wishlistService.addKeyword(ME, "치"));
    }

    @Test
    @DisplayName("WL-3 내 키워드를 지운다")
    void deleteKeyword() {
        // given
        Long keywordId = wishlistService.addKeyword(ME, "치이카와").keywordId();

        // when
        wishlistService.deleteKeyword(ME, keywordId);

        // then
        assertTrue(wishlistService.getKeywords(ME).keywords().isEmpty());
    }

    @Test
    @DisplayName("WL-3 다른 회원의 키워드는 없는 키워드로 보고 MEMBER_503")
    void deleteKeyword_otherMemberKeyword() {
        // given
        Long keywordId = wishlistService.addKeyword(8L, "치이카와").keywordId();

        // when · then
        assertThrows(WishlistKeywordNotFoundException.class, () -> wishlistService.deleteKeyword(ME, keywordId));
    }
}
