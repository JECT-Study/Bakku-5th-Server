package com.ject.user.domain;

import com.ject.user.domain.domain.BirthDate;
import com.ject.user.domain.domain.Gender;
import com.ject.user.domain.domain.MannerScore;
import com.ject.user.domain.domain.MannerTier;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.Nickname;
import com.ject.user.domain.domain.SocialProvider;
import com.ject.user.domain.exception.MemberAlreadyWithdrawnException;
import com.ject.user.domain.exception.MemberNotFoundException;
import com.ject.user.domain.exception.NicknameChangeTooSoonException;
import com.ject.user.domain.exception.SameNicknameException;
import com.ject.user.domain.exception.UnderAgeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemberTest {

    private static final Instant NOW = Instant.parse("2026-11-06T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 6);

    @Test
    @DisplayName("가입하면 ACTIVE 상태이고 완료 횟수는 0, 닉네임 변경 시각은 비어 있다")
    void create() {
        // when
        Member member = signup(LocalDate.of(2000, 1, 1), Gender.FEMALE);

        // then
        assertEquals(MemberStatus.ACTIVE, member.getStatus());
        assertEquals(0, member.getCompletedCount());
        assertNull(member.getNicknameChangedAt());
        assertEquals(NOW, member.getCreatedAt());
        assertEquals(NOW, member.getMarketingChangedAt());
    }

    @Test
    @DisplayName("성별은 입력하지 않아도 가입할 수 있다")
    void createWithoutGender() {
        // when
        Member member = signup(LocalDate.of(2000, 1, 1), null);

        // then
        assertNull(member.getGender());
    }

    @Test
    @DisplayName("만 14세 미만은 가입할 수 없다")
    void createUnderAge() {
        assertThrows(UnderAgeException.class, () -> signup(LocalDate.of(2012, 11, 7), null));
    }

    @Test
    @DisplayName("만 14세 판정은 전달받은 오늘 날짜 기준이다")
    void ageUsesGivenDate() {
        // given: 14번째 생일이 11/6
        BirthDate birthDate = new BirthDate(LocalDate.of(2012, 11, 6));

        // when & then
        assertThrows(UnderAgeException.class, () -> Member.create(SocialProvider.KAKAO, "hash", new Nickname("바꾸"),
                birthDate, null, false, null, NOW, LocalDate.of(2026, 11, 5)));
        assertDoesNotThrow(() -> Member.create(SocialProvider.KAKAO, "hash", new Nickname("바꾸"), birthDate,
                null, false, null, NOW, LocalDate.of(2026, 11, 6)));
    }

    @Test
    @DisplayName("탈퇴하면 닉네임 · 생년월일 · 성별을 비우고 소셜 식별값 해시는 남긴다")
    void withdraw() {
        // given
        Member member = signup(LocalDate.of(2000, 1, 1), Gender.MALE);
        Instant withdrawnAt = NOW.plusSeconds(60);

        // when
        member.withdraw(withdrawnAt);

        // then
        assertTrue(member.isWithdrawn());
        assertNull(member.getNickname());
        assertNull(member.getBirthDate());
        assertNull(member.getGender());
        assertEquals("hash", member.getSocialIdHash());
        assertEquals(withdrawnAt, member.getWithdrawnAt());
    }

    @Test
    @DisplayName("이미 탈퇴한 회원은 다시 탈퇴할 수 없다")
    void withdrawTwice() {
        // given
        Member member = signup(LocalDate.of(2000, 1, 1), null);
        member.withdraw(NOW);

        // when & then
        assertThrows(MemberAlreadyWithdrawnException.class, () -> member.withdraw(NOW));
    }

    @Test
    @DisplayName("교환 완료 횟수는 1씩 늘어난다")
    void increaseCompletedCount() {
        // given
        Member member = signup(LocalDate.of(2000, 1, 1), null);

        // when
        member.increaseCompletedCount();
        member.increaseCompletedCount();

        // then
        assertEquals(2, member.getCompletedCount());
    }

    @Test
    @DisplayName("영구 정지 회원은 탈퇴하지 않았지만 상대에게는 탈퇴한 회원으로 보인다")
    void bannedAppearsWithdrawn() {
        // given
        Member banned = restoreWithStatus(MemberStatus.BANNED);
        Member restricted = restoreWithStatus(MemberStatus.RESTRICTED);

        // when & then
        assertFalse(banned.isWithdrawn());
        assertTrue(banned.appearsWithdrawn());
        assertFalse(restricted.appearsWithdrawn());
    }

    @Test
    @DisplayName("탈퇴 시각 + 7일부터 같은 소셜 계정으로 다시 가입할 수 있다")
    void canRejoinAfter7Days() {
        // given
        Member member = restoreWithStatus(MemberStatus.ACTIVE);
        member.withdraw(NOW);
        Instant rejoinAt = NOW.plus(Duration.ofDays(7));

        // when & then
        assertEquals(rejoinAt, member.rejoinAvailableAt());
        assertFalse(member.canRejoin(rejoinAt.minusSeconds(1)));
        assertTrue(member.canRejoin(rejoinAt));
    }

    @Test
    @DisplayName("탈퇴하지 않은 회원은 재가입 시각이 없다")
    void rejoinAvailableAtRequiresWithdrawal() {
        // given
        Member member = restoreWithStatus(MemberStatus.ACTIVE);

        // when & then
        assertThrows(IllegalStateException.class, member::rejoinAvailableAt);
    }

    @Test
    @DisplayName("마케팅 수신 동의를 바꾸면 값과 변경 일시가 바뀐다")
    void changeMarketingConsent() {
        // given
        Member member = signup(LocalDate.of(2000, 1, 1), null);
        Instant later = NOW.plus(Duration.ofDays(1));

        // when
        member.changeMarketingConsent(false, later);

        // then
        assertFalse(member.isMarketingAgreed());
        assertEquals(later, member.getMarketingChangedAt());
    }

    @Test
    @DisplayName("마케팅 수신 동의를 같은 값으로 보내면 변경 일시는 그대로다")
    void changeMarketingConsent_sameValue() {
        // given
        Member member = signup(LocalDate.of(2000, 1, 1), null);

        // when
        member.changeMarketingConsent(true, NOW.plus(Duration.ofDays(1)));

        // then
        assertTrue(member.isMarketingAgreed());
        assertEquals(NOW, member.getMarketingChangedAt());
    }

    @Test
    @DisplayName("닉네임을 바꾼 적이 없으면 지금 바꿀 수 있다")
    void nicknameChangeableAt_neverChanged() {
        // given
        Member member = signup(LocalDate.of(2000, 1, 1), null);

        // when & then
        assertNull(member.nicknameChangeableAt(NOW));
    }

    @Test
    @DisplayName("닉네임을 바꾸면 30일 뒤부터 다시 바꿀 수 있다")
    void nicknameChangeableAt_after30Days() {
        // given
        Instant changedAt = NOW;
        Instant changeableAt = changedAt.plus(Duration.ofDays(30));
        Member member = Member.restore(1L, SocialProvider.NAVER, "hash", new Nickname("바꾸"),
                new BirthDate(LocalDate.of(2000, 1, 1)), null, MemberStatus.ACTIVE, null, 0, false, NOW, changedAt,
                null, NOW, null);

        // when & then
        assertEquals(changeableAt, member.nicknameChangeableAt(changeableAt.minusSeconds(1)));
        assertNull(member.nicknameChangeableAt(changeableAt));
    }

    private static Member signup(LocalDate birthDate, Gender gender) {
        return Member.create(SocialProvider.KAKAO, "hash", new Nickname("바꾸"), new BirthDate(birthDate),
                gender, true, null, NOW, TODAY);
    }

    @Test
    @DisplayName("이용 제한은 해제 일시 전까지만 제한 중이고, 해제 일시가 되면 상태를 안 바꿔도 풀린다")
    void restrictedUntilReleaseTime() {
        // given
        Instant until = NOW.plusSeconds(3600);
        Member restricted = Member.restore(1L, SocialProvider.NAVER, "hash", new Nickname("바꾸"),
                new BirthDate(LocalDate.of(2000, 1, 1)), null, MemberStatus.RESTRICTED, until, 3, false, NOW, null,
                null, NOW, null);

        // when & then
        assertTrue(restricted.isRestrictedAt(NOW));
        assertTrue(restricted.isRestrictedAt(until.minusSeconds(1)));
        assertFalse(restricted.isRestrictedAt(until));
    }

    @Test
    @DisplayName("이용 중 · 정지 · 탈퇴 회원은 이용 제한이 아니다")
    void notRestrictedStatuses() {
        assertFalse(restoreWithStatus(MemberStatus.ACTIVE).isRestrictedAt(NOW));
        assertFalse(restoreWithStatus(MemberStatus.BANNED).isRestrictedAt(NOW));
        assertFalse(restoreWithStatus(MemberStatus.WITHDRAWN).isRestrictedAt(NOW));
    }

    @Test
    @DisplayName("닉네임을 바꾸면 변경 시각이 남고, 30일 동안은 다시 바꿀 수 없다")
    void changeNickname() {
        // given
        Member member = restoreWithStatus(MemberStatus.ACTIVE);

        // when
        member.changeNickname(new Nickname("하치와레러버"), NOW);

        // then
        assertEquals("하치와레러버", member.getNickname().value());
        assertEquals(NOW, member.getNicknameChangedAt());
        assertEquals(NOW.plus(Member.NICKNAME_CHANGE_INTERVAL), member.nicknameChangeableAt(NOW));
        assertThrows(NicknameChangeTooSoonException.class,
                () -> member.changeNickname(new Nickname("쿠로미덕후"), NOW.plusSeconds(60)));
    }

    @Test
    @DisplayName("지금 닉네임과 똑같으면 바꿀 수 없고, 영문 대소문자만 다르면 바꿀 수 있다")
    void changeNicknameSame() {
        // given
        Member member = restoreWithStatus(MemberStatus.ACTIVE);

        // when & then
        assertThrows(SameNicknameException.class, () -> member.changeNickname(new Nickname("바꾸"), NOW));
        Member english = Member.restore(1L, SocialProvider.NAVER, "hash", new Nickname("Bakku"),
                new BirthDate(LocalDate.of(2000, 1, 1)), null, MemberStatus.ACTIVE, null, 3, false, NOW, null, null,
                NOW, null);
        english.changeNickname(new Nickname("bakku"), NOW);
        assertEquals("bakku", english.getNickname().value());
    }

    @Test
    @DisplayName("교환이 0회면 매너 지표 숫자 · 구간 이름을 보여 주지 않는다")
    void mannerBeforeFirstExchange() {
        // given
        Member member = restoreWithManner(0, 50);

        // when & then
        assertNull(member.displayedMannerScore());
        assertNull(member.mannerTier());
    }

    @Test
    @DisplayName("교환이 있으면 매너 지표 숫자는 0~100으로 자른 값이고 구간 이름이 함께 나온다")
    void mannerAfterExchange() {
        // given
        Member member = restoreWithManner(3, 104);

        // when & then
        assertEquals(100, member.displayedMannerScore());
        assertEquals(MannerTier.PRO_COLLECTOR, member.mannerTier());
    }

    private static Member restoreWithManner(int completedCount, int mannerScore) {
        return Member.restore(1L, SocialProvider.NAVER, "hash", new Nickname("바꾸"),
                new BirthDate(LocalDate.of(2000, 1, 1)), null, MemberStatus.ACTIVE, null, completedCount,
                new MannerScore(mannerScore), false, NOW, null, null, NOW, null);
    }

    private static Member restoreWithStatus(MemberStatus status) {
        return Member.restore(1L, SocialProvider.NAVER, "hash", new Nickname("바꾸"),
                new BirthDate(LocalDate.of(2000, 1, 1)), null, status, null, 3, false, NOW, null, null, NOW, null);
    }

    @Test
    @DisplayName("운영자가 기간 이용 제한을 걸면 상태와 해제 일시가 함께 바뀐다")
    void restrictUntil() {
        Member member = restoreWithStatus(MemberStatus.ACTIVE);
        Instant until = NOW.plusSeconds(7 * 24 * 60 * 60);

        member.restrictUntil(until, NOW);

        assertEquals(MemberStatus.RESTRICTED, member.getStatus());
        assertEquals(until, member.getRestrictedUntil());
        assertTrue(member.isRestrictedAt(NOW));
        assertFalse(member.isRestrictedAt(until));
    }

    @Test
    @DisplayName("해제 일시가 지금이거나 지난 때면 기간 이용 제한을 걸지 않는다")
    void restrictUntilRejectsPast() {
        Member member = restoreWithStatus(MemberStatus.ACTIVE);

        assertThrows(IllegalArgumentException.class, () -> member.restrictUntil(NOW, NOW));
        assertThrows(IllegalArgumentException.class, () -> member.restrictUntil(NOW.minusSeconds(1), NOW));
        assertThrows(IllegalArgumentException.class, () -> member.restrictUntil(null, NOW));
        assertEquals(MemberStatus.ACTIVE, member.getStatus());
    }

    @Test
    @DisplayName("영구 정지는 해제 일시를 비우고, 상대 화면에는 탈퇴한 회원처럼 보인다")
    void ban() {
        Member member = restoreWithStatus(MemberStatus.ACTIVE);
        member.restrictUntil(NOW.plusSeconds(60), NOW);

        member.ban();

        assertEquals(MemberStatus.BANNED, member.getStatus());
        assertNull(member.getRestrictedUntil());
        assertTrue(member.isBanned());
        assertTrue(member.appearsWithdrawn());
    }

    @Test
    @DisplayName("해제하면 이용 중으로 돌아가고 해제 일시가 비워진다")
    void liftRestriction() {
        Member member = restoreWithStatus(MemberStatus.ACTIVE);
        member.ban();

        member.liftRestriction();

        assertEquals(MemberStatus.ACTIVE, member.getStatus());
        assertNull(member.getRestrictedUntil());
        assertFalse(member.isRestrictedAt(NOW));
    }

    @Test
    @DisplayName("탈퇴한 회원에게는 운영 조치를 하지 않는다 (MEMBER_201)")
    void operationOnWithdrawnMember() {
        Member member = restoreWithStatus(MemberStatus.ACTIVE);
        member.withdraw(NOW);

        assertThrows(MemberNotFoundException.class, () -> member.restrictUntil(NOW.plusSeconds(60), NOW));
        assertThrows(MemberNotFoundException.class, member::ban);
        assertThrows(MemberNotFoundException.class, member::liftRestriction);
    }
}
