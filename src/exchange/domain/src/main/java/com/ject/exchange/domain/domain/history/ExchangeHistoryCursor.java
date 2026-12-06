package com.ject.exchange.domain.domain.history;

import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;

/**
 * 교환 내역 keyset cursor. 정렬 키(resolvedAt 내림차순, 동률 exchangeId 내림차순)를 그대로 담는다.
 * API 응답·요청의 opaque 문자열로 {@link #encode()}·{@link #decode(String)}가 서로 되돌린다 (G-04-1, AC-6)
 *
 * @param resolvedAt 이전 페이지 마지막 항목의 결과 확정 시각
 * @param exchangeId 이전 페이지 마지막 항목의 교환 ID
 */
public record ExchangeHistoryCursor(Instant resolvedAt, Long exchangeId) {

    private static final String SEPARATOR = ":";

    public static ExchangeHistoryCursor of(Instant resolvedAt, Long exchangeId) {
        return new ExchangeHistoryCursor(resolvedAt, exchangeId);
    }

    /**
     * opaque 문자열을 cursor로 되돌린다. null이면 첫 페이지를 뜻하는 null을 그대로 돌려준다. 형식이 깨진
     * 값은 {@link ExchangeException}({@code INVALID_HISTORY_CURSOR})로 명시적 400 처리한다 (review-1).
     * epochSecond·nanoOfSecond를 따로 담아 {@link Instant}의 나노초 정밀도를 그대로 되돌린다 (review-2)
     */
    public static ExchangeHistoryCursor decode(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8);
            int firstSeparator = decoded.indexOf(SEPARATOR);
            int secondSeparator = firstSeparator < 0 ? -1 : decoded.indexOf(SEPARATOR, firstSeparator + 1);
            if (firstSeparator < 0 || secondSeparator < 0) {
                throw new IllegalArgumentException("cursor 형식이 올바르지 않습니다.");
            }
            long epochSecond = Long.parseLong(decoded.substring(0, firstSeparator));
            int nanoOfSecond = Integer.parseInt(decoded.substring(firstSeparator + 1, secondSeparator));
            long exchangeId = Long.parseLong(decoded.substring(secondSeparator + 1));
            return new ExchangeHistoryCursor(Instant.ofEpochSecond(epochSecond, nanoOfSecond), exchangeId);
        } catch (IllegalArgumentException | DateTimeException malformed) {
            throw new ExchangeException(ExchangeErrorCode.INVALID_HISTORY_CURSOR);
        }
    }

    /**
     * API 응답의 opaque nextCursor 문자열로 인코딩한다. epochSecond·nanoOfSecond를 따로 담아
     * {@link Instant}의 나노초 정밀도를 밀리초로 깎지 않는다 (review-2)
     */
    public String encode() {
        String raw = resolvedAt.getEpochSecond() + SEPARATOR + resolvedAt.getNano() + SEPARATOR + exchangeId;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
