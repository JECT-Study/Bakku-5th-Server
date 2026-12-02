package com.ject.user.domain;

import com.ject.user.domain.domain.WishlistKeyword;
import com.ject.user.domain.exception.InvalidWishlistKeywordException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WishlistKeywordTest {

    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");
    /** 한글 · 일본어 IME가 넣는 전각 공백 (U+3000) */
    private static final String IDEOGRAPHIC_SPACE = "　";

    @Test
    @DisplayName("띄어쓰기를 빼고 소문자로 바꾼 값으로 중복을 비교한다")
    void normalize() {
        // given
        WishlistKeyword keyword = WishlistKeyword.create(1L, "Chiikawa 인형", NOW);

        // when
        String normalized = keyword.getNormalized();

        // then
        assertEquals("chiikawa인형", normalized);
        assertEquals("Chiikawa 인형", keyword.getKeyword());
    }

    @Test
    @DisplayName("IME가 넣는 전각 공백도 빼고 비교한다")
    void normalize_ideographicSpace() {
        // given
        String withIdeographicSpace = "치이" + IDEOGRAPHIC_SPACE + "카와";

        // when
        WishlistKeyword keyword = WishlistKeyword.create(1L, withIdeographicSpace, NOW);

        // then
        assertEquals("치이카와", keyword.getNormalized());
    }

    @Test
    @DisplayName("전각 공백만 있는 키워드는 형식 오류")
    void create_onlyIdeographicSpace() {
        // given
        String blank = IDEOGRAPHIC_SPACE + IDEOGRAPHIC_SPACE;

        // when · then
        assertThrows(InvalidWishlistKeywordException.class, () -> WishlistKeyword.create(1L, blank, NOW));
    }

    @Test
    @DisplayName("2자 미만이거나 20자를 넘으면 형식 오류")
    void create_invalidLength() {
        // given
        String tooShort = "치";
        String tooLong = "가".repeat(21);

        // when · then
        assertThrows(InvalidWishlistKeywordException.class, () -> WishlistKeyword.create(1L, tooShort, NOW));
        assertThrows(InvalidWishlistKeywordException.class, () -> WishlistKeyword.create(1L, tooLong, NOW));
    }

    @Test
    @DisplayName("띄어쓰기를 빼면 2자가 안 되는 키워드는 형식 오류")
    void create_blankPadded() {
        // given
        String padded = "치 ";

        // when · then
        assertThrows(InvalidWishlistKeywordException.class, () -> WishlistKeyword.create(1L, padded, NOW));
    }

    @Test
    @DisplayName("등록할 수 있는 수는 10개다")
    void maxCount() {
        // given · when · then
        assertEquals(10, WishlistKeyword.MAX_COUNT);
    }
}
