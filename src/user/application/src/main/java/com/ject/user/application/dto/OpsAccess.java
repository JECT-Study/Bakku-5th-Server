package com.ject.user.application.dto;

import java.time.Instant;

/**
 * 운영 전용 경로 호출 1건의 열람 · 조치 기록 (PM 12/04, 1년 이상 보관).
 * 누가 어떤 신고 · 회원을 봤는지 남겨야 해서 경로와 질의 문자열을 그대로 둔다.
 * 긴 값은 저장 칸에 맞춰 자른다. 기록이 들어가지 않아 호출이 실패하는 쪽이 더 나쁘다.
 *
 * @param actor       호출한 운영자. 운영자별 키에 붙인 이름이고, 공용 키로 들어오면 식별할 수 없어 "공용"이다
 * @param method      HTTP 메서드
 * @param path        호출 경로 (대상 id가 경로에 들어 있다)
 * @param query       질의 문자열, 없으면 null
 * @param status      응답 상태 코드
 * @param requestedAt 호출 시각
 */
public record OpsAccess(String actor, String method, String path, String query, int status, Instant requestedAt) {

    private static final int ACTOR_MAX_LENGTH = 50;
    private static final int PATH_MAX_LENGTH = 255;

    public OpsAccess {
        actor = cut(actor, ACTOR_MAX_LENGTH);
        path = cut(path, PATH_MAX_LENGTH);
        query = cut(query, PATH_MAX_LENGTH);
    }

    private static String cut(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
