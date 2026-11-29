package com.ject.chat.domain.domain.message;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * CH-4 멱등 재요청 판정을 위한 요청 fingerprint. chatRoomId · type · TEXT 원문 또는 IMAGE 요청 key 순서로
 * 계산하고 sender · UUID는 포함하지 않는다. IMAGE는 임시 key 기준으로 계산해 정식 key 저장 뒤에도 같은
 * 재요청을 비교할 수 있게 한다
 */
public final class ChatMessageRequestFingerprint {

    private static final String ALGORITHM = "SHA-256";
    private static final char SEPARATOR = ':';

    private ChatMessageRequestFingerprint() {
    }

    /**
     * {@code chatRoomId}, {@code typeName}, {@code payload}를 ':'로 이어 해시한다. payload는 이미
     * 모호하지 않게 canonicalize된 문자열이어야 한다 (TEXT 원문 그대로, IMAGE는 {@link #canonicalizeKeys}
     * 결과)
     */
    public static String compute(Long chatRoomId, String typeName, String payload) {
        String canonical = chatRoomId + String.valueOf(SEPARATOR) + typeName + SEPARATOR + payload;
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(ALGORITHM + "을 사용할 수 없습니다.", e);
        }
    }

    /**
     * IMAGE key 목록을 길이-prefix(netstring 형식, {@code <UTF-8 byte 길이>:<내용>})로 이어 붙여 key
     * 내용에 어떤 문자가 와도 경계가 모호해지지 않게 한다. 순서가 다르면 다른 값이 된다
     */
    public static String canonicalizeKeys(List<String> keys) {
        StringBuilder canonical = new StringBuilder();
        for (String key : keys) {
            int byteLength = key.getBytes(StandardCharsets.UTF_8).length;
            canonical.append(byteLength).append(SEPARATOR).append(key);
        }
        return canonical.toString();
    }
}
