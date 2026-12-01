package com.ject.user.api.dto.response;

import com.ject.user.api.dto.enums.Gender;
import com.ject.user.api.dto.enums.MannerTier;
import com.ject.user.api.dto.enums.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Schema(description = "내 정보. 마이페이지 요약 · 내 프로필에 사용. 구현 전 · 출시 후 필드는 지금 null")
public record MyInfoResponse(
        @Schema(description = "회원 ID", example = "101")
        Long userId,

        @Schema(description = "닉네임", example = "쿠로미덕후")
        String nickname,

        @Schema(description = "가입에 쓴 소셜 계정. 탈퇴 때 FE가 이 값으로 카카오 · 네이버 연결을 끊는다 (결정 C17)", example = "KAKAO")
        SocialProvider provider,

        @Schema(description = "생년월일 (본인만, 읽기 전용)", example = "2001-03-15")
        LocalDate birthDate,

        @Schema(description = "성별 (본인만, 읽기 전용). 가입 때 비워 뒀으면 null", example = "FEMALE", nullable = true)
        Gender gender,

        @Schema(description = "교환 완료 횟수. 0이면 FE가 '첫 교환을 기다리고 있어요'", example = "12")
        int completedCount,

        @Schema(description = "다음 닉네임 변경 가능 시각. null이면 지금 변경 가능 (가입 직후 포함)", nullable = true)
        OffsetDateTime nicknameChangeableAt,

        @Schema(description = "마케팅 정보 수신 동의 여부 (MB-7)", example = "false")
        boolean marketingAgreed,

        @Schema(description = "가입 시각", example = "2026-11-27T10:00:00+09:00")
        OffsetDateTime createdAt,

        @Schema(description = "매너 지표 숫자. 본인만 숫자를 본다 (G-03-1). 교환 0회면 null", example = "50",
                nullable = true)
        Integer mannerScore,

        @Schema(description = "매너 지표 구간 이름. 다른 회원 화면에는 이 이름만 보인다. 교환 0회면 null",
                example = "GOODS_HUNTER", nullable = true)
        MannerTier mannerTier,

        @Schema(description = "받은 후기 단계별 개수. 출시 후라 지금은 null", nullable = true)
        ReceivedReviewsResponse receivedReviews,

        @Schema(description = "노쇼 기록 요약. 구현 전이라 지금은 null", nullable = true)
        NoShowSummaryResponse noShow,

        @Schema(description = "위반 경고 누적 횟수. 신고 처리에서 경고로 기록된 건수", example = "0")
        Integer warningCount,

        @Schema(description = "이용 제한 해제 일시. 제한 중이 아니면 null", example = "2026-12-09T00:00:00+09:00",
                nullable = true)
        OffsetDateTime restrictedUntil
) {
}
