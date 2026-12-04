package com.ject.user.api.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 운영 전용 경로(/api/ops/**) 설정. 관리자 페이지(H)가 생기기 전까지 쓰는 임시 경로다 (PM 12/02).
 *
 * @param apiKey  모든 운영자가 함께 쓰는 키. 열람 기록에 운영자를 남길 수 없어 되도록 apiKeys를 쓴다
 * @param apiKeys 운영자별 키. {@code 이름:키,이름:키} 형식이고, 어떤 키로 들어왔는지로 운영자를 식별해
 *                열람 기록에 남긴다 (PM 12/04). 둘 다 비우면 경로를 쓸 수 없다(로컬 · dev 기본)
 */
@ConfigurationProperties(prefix = "app.ops")
public record OpsProperties(String apiKey, String apiKeys) {

    /** 공용 키로 들어와 운영자를 알 수 없을 때 기록에 남기는 이름 */
    public static final String SHARED_ACTOR = "공용";

    public OpsProperties {
        apiKey = apiKey == null ? "" : apiKey.trim();
        apiKeys = apiKeys == null ? "" : apiKeys.trim();
    }

    public boolean enabled() {
        return !apiKey.isEmpty() || !apiKeys.isEmpty();
    }

    public boolean sharedKeyOnly() {
        return !apiKey.isEmpty() && apiKeys.isEmpty();
    }

    /**
     * 키 → 운영자 이름. 공용 키도 {@link #SHARED_ACTOR} 이름으로 함께 담아 한 번에 확인한다.
     * 이름이 없거나 키가 빈 항목은 버린다.
     */
    public Map<String, String> actorsByKey() {
        Map<String, String> actors = new LinkedHashMap<>();
        for (String entry : apiKeys.split(",")) {
            String[] pair = entry.split(":", 2);
            if (pair.length < 2) {
                continue;
            }
            String actor = pair[0].trim();
            String key = pair[1].trim();
            if (!actor.isEmpty() && !key.isEmpty()) {
                actors.put(key, actor);
            }
        }
        if (!apiKey.isEmpty()) {
            actors.putIfAbsent(apiKey, SHARED_ACTOR);
        }
        return actors;
    }
}
