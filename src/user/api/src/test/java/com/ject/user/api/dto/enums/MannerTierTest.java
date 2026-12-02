package com.ject.user.api.dto.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MannerTierTest {

    /**
     * 컨트롤러가 application이 준 구간 이름 문자열을 {@code valueOf}로 바꾸므로, 이름이 어긋나면 응답이 500이 된다.
     * api는 domain을 의존하지 않아(implementation) 두 enum을 직접 비교할 수 없어 이름을 고정해 둔다.
     * 이름을 바꿀 때는 domain MannerTier · application 테스트(MemberServiceTest · MemberProfileServiceTest)도 함께 바꾼다.
     */
    @Test
    @DisplayName("매너 지표 구간 이름은 domain · application과 같은 이름을 쓴다")
    void namesMatchDomain() {
        // when
        List<String> names = Stream.of(MannerTier.values()).map(Enum::name).toList();

        // then
        assertEquals(List.of("PRO_COLLECTOR", "GOODS_HUNTER", "TRAINEE"), names);
    }
}
