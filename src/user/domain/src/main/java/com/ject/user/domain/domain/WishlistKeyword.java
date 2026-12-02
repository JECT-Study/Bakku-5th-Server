package com.ject.user.domain.domain;

import com.ject.user.domain.exception.InvalidWishlistKeywordException;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 위시리스트 키워드 (A-06-1, G-05-1). 한 회원이 최대 10개를 등록하고, 띄어쓰기 · 대소문자를 무시해 중복을 막는다.
 * 금지어는 저장하고 경고만 하는데, 금지어 목록(A-05-2)이 출시 후라 지금은 걸러내지 않는다.
 */
public class WishlistKeyword {

    /** 등록할 수 있는 키워드 수 (G-05-1 'N / 10') */
    public static final int MAX_COUNT = 10;

    private static final int MIN_LENGTH = 2;
    private static final int MAX_LENGTH = 20;
    /** 자바 정규식 \s는 ASCII 공백만 잡아서, IME가 넣는 전각 공백(U+3000) 같은 유니코드 공백도 함께 뺀다 */
    private static final Pattern WHITESPACE = Pattern.compile("[\\s\\p{Z}]");

    private final Long id;
    private final Long memberId;
    private final String keyword;
    private final String normalized;
    private final Instant createdAt;

    private WishlistKeyword(Long id, Long memberId, String keyword, String normalized, Instant createdAt) {
        this.id = id;
        this.memberId = Objects.requireNonNull(memberId);
        this.keyword = Objects.requireNonNull(keyword);
        this.normalized = Objects.requireNonNull(normalized);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    /**
     * @throws InvalidWishlistKeywordException 2~20자가 아니거나 띄어쓰기를 빼면 2자가 안 될 때 (COMMON_001)
     */
    public static WishlistKeyword create(Long memberId, String keyword, Instant now) {
        validate(keyword);
        return new WishlistKeyword(null, memberId, keyword, normalize(keyword), now);
    }

    // 저장소에서 읽어온 데이터로 복원할 때 사용
    public static WishlistKeyword restore(Long id, Long memberId, String keyword, String normalized,
                                          Instant createdAt) {
        return new WishlistKeyword(id, memberId, keyword, normalized, createdAt);
    }

    /**
     * 중복 검사용 값. 띄어쓰기를 빼고 영문 대소문자를 구분하지 않는다 (G-05-1). 저장 · 표시는 keyword 그대로 쓴다.
     */
    public static String normalize(String keyword) {
        return keyword == null ? "" : WHITESPACE.matcher(keyword).replaceAll("").toLowerCase(Locale.ROOT);
    }

    private static void validate(String keyword) {
        if (keyword == null || keyword.length() < MIN_LENGTH || keyword.length() > MAX_LENGTH) {
            throw new InvalidWishlistKeywordException("키워드는 " + MIN_LENGTH + "~" + MAX_LENGTH + "자여야 합니다.");
        }
        // 띄어쓰기만으로 길이를 채운 키워드는 중복 검사 값이 비어 같은 키워드로 뭉친다
        if (normalize(keyword).length() < MIN_LENGTH) {
            throw new InvalidWishlistKeywordException("띄어쓰기를 빼고 " + MIN_LENGTH + "자 이상이어야 합니다.");
        }
    }

    public Long getId() {
        return id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public String getKeyword() {
        return keyword;
    }

    public String getNormalized() {
        return normalized;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
