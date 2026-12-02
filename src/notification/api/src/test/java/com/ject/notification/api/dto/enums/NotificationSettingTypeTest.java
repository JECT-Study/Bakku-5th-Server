package com.ject.notification.api.dto.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationSettingTypeTest {

    /**
     * 컨트롤러가 application이 준 토글 이름 문자열을 {@code valueOf}로 바꾸므로, 이름이 어긋나면 응답이 500이 된다.
     * api는 domain을 의존하지 않아(implementation) 두 enum을 직접 비교할 수 없어 이름과 순서를 고정해 둔다.
     * 이름 · 순서를 바꿀 때는 domain NotificationSettingType과 마이그레이션의 type CHECK 제약도 함께 바꾼다.
     */
    @Test
    @DisplayName("알림 설정 토글 이름 · 순서는 domain과 같다")
    void namesMatchDomain() {
        // when
        List<String> names = Stream.of(NotificationSettingType.values()).map(Enum::name).toList();

        // then
        assertEquals(List.of("EXCHANGE_REQUEST", "CHAT", "APPOINTMENT", "WISHLIST_KEYWORD", "NOW_EXCHANGE_REPEAT",
                "MARKETING"), names);
    }
}
