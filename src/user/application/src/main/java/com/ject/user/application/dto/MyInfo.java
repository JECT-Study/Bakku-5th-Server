package com.ject.user.application.dto;

import com.ject.user.domain.domain.MannerTier;
import com.ject.user.domain.domain.Member;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 내 정보 (MB-2). 마이페이지 요약(G-01-1) · 내 프로필(G-03-1)에 쓴다.
 *
 * @param provider             가입에 쓴 소셜 계정 (KAKAO · NAVER · APPLE)
 * @param gender               선택 입력이라 null 가능
 * @param nicknameChangeableAt 지금 닉네임을 바꿀 수 있으면 null
 * @param mannerScore          매너 지표 숫자 (0~100), 교환 0회면 null
 * @param mannerTier           매너 지표 구간 이름 (PRO_COLLECTOR · GOODS_HUNTER · TRAINEE), 교환 0회면 null
 * @param warningCount         위반 경고 누적 횟수 (A-03-1). 신고 처리에서 경고로 기록된 건수다
 * @param restrictedUntil      이용 제한이 풀리는 시각, 제한 중이 아니면 null
 */
public record MyInfo(
        Long userId,
        String nickname,
        String provider,
        LocalDate birthDate,
        String gender,
        int completedCount,
        Instant nicknameChangeableAt,
        boolean marketingAgreed,
        Instant createdAt,
        Integer mannerScore,
        String mannerTier,
        int warningCount,
        Instant restrictedUntil
) {

    public static MyInfo from(Member member, int warningCount, Instant now) {
        MannerTier tier = member.mannerTier();
        return new MyInfo(
                member.getId(),
                member.getNickname().value(),
                member.getProvider().name(),
                member.getBirthDate().value(),
                member.getGender() == null ? null : member.getGender().name(),
                member.getCompletedCount(),
                member.nicknameChangeableAt(now),
                member.isMarketingAgreed(),
                member.getCreatedAt(),
                member.displayedMannerScore(),
                tier == null ? null : tier.name(),
                warningCount,
                member.isRestrictedAt(now) ? member.getRestrictedUntil() : null
        );
    }
}
