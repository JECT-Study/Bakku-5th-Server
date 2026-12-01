package com.ject.user.domain.domain;

import com.ject.user.domain.exception.MemberAlreadyWithdrawnException;
import com.ject.user.domain.exception.MemberNotFoundException;
import com.ject.user.domain.exception.NicknameChangeTooSoonException;
import com.ject.user.domain.exception.SameNicknameException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 회원 Aggregate Root. 다른 BC는 회원을 id(FK)로만 참조한다.
 * 탈퇴해도 행은 남기고 개인정보만 비운다 (결정 A4-2). 소셜 식별값은 HMAC 해시로만 갖는다 (결정 A4-1 · C9).
 */
public class Member {

    private static final Duration REJOIN_WAITING_PERIOD = Duration.ofDays(7);
    /** 닉네임은 이 간격에 한 번 바꿀 수 있다 (G-03-2) */
    public static final Duration NICKNAME_CHANGE_INTERVAL = Duration.ofDays(30);

    private final Long id;
    private final SocialProvider provider;
    private final String socialIdHash;
    private Nickname nickname;
    private BirthDate birthDate;
    private Gender gender;
    private MemberStatus status;
    private Instant restrictedUntil;
    private int completedCount;
    private final MannerScore mannerScore;
    private boolean marketingAgreed;
    private Instant marketingChangedAt;
    private Instant nicknameChangedAt;
    private final Long previousMemberId;
    private final Instant createdAt;
    private Instant withdrawnAt;

    private Member(Long id, SocialProvider provider, String socialIdHash, Nickname nickname, BirthDate birthDate,
                   Gender gender, MemberStatus status, Instant restrictedUntil, int completedCount,
                   MannerScore mannerScore, boolean marketingAgreed, Instant marketingChangedAt,
                   Instant nicknameChangedAt, Long previousMemberId, Instant createdAt, Instant withdrawnAt) {
        this.id = id;
        this.mannerScore = Objects.requireNonNull(mannerScore);
        this.provider = Objects.requireNonNull(provider);
        this.socialIdHash = Objects.requireNonNull(socialIdHash);
        this.nickname = nickname;
        this.birthDate = birthDate;
        this.gender = gender;
        this.status = Objects.requireNonNull(status);
        this.restrictedUntil = restrictedUntil;
        this.completedCount = completedCount;
        this.marketingAgreed = marketingAgreed;
        this.marketingChangedAt = marketingChangedAt;
        this.nicknameChangedAt = nicknameChangedAt;
        this.previousMemberId = previousMemberId;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.withdrawnAt = withdrawnAt;
    }

    /**
     * 가입. 만 14세 미만이면 가입할 수 없다 (A-04-1).
     * 가입 때 정한 닉네임은 변경 횟수에 넣지 않으므로 nicknameChangedAt은 비워 둔다 (결정 D2).
     *
     * @param gender           선택 입력, null 가능
     * @param previousMemberId 탈퇴 후 재가입이면 이전 회원 id, 아니면 null (결정 A4-3)
     * @param today            서비스 시간대 기준 오늘 날짜 (결정 A6-1)
     */
    public static Member create(SocialProvider provider, String socialIdHash, Nickname nickname, BirthDate birthDate,
                                Gender gender, boolean marketingAgreed, Long previousMemberId, Instant now,
                                LocalDate today) {
        Objects.requireNonNull(nickname);
        Objects.requireNonNull(birthDate);
        birthDate.ensureSignupAge(today);
        return new Member(null, provider, socialIdHash, nickname, birthDate, gender, MemberStatus.ACTIVE, null, 0,
                MannerScore.start(), marketingAgreed, now, null, previousMemberId, now, null);
    }

    /**
     * 저장소에서 읽어온 데이터로 복원할 때 사용한다.
     */
    public static Member restore(Long id, SocialProvider provider, String socialIdHash, Nickname nickname,
                                 BirthDate birthDate, Gender gender, MemberStatus status, Instant restrictedUntil,
                                 int completedCount, MannerScore mannerScore, boolean marketingAgreed,
                                 Instant marketingChangedAt, Instant nicknameChangedAt, Long previousMemberId,
                                 Instant createdAt, Instant withdrawnAt) {
        return new Member(id, provider, socialIdHash, nickname, birthDate, gender, status, restrictedUntil,
                completedCount, mannerScore, marketingAgreed, marketingChangedAt, nicknameChangedAt,
                previousMemberId, createdAt, withdrawnAt);
    }

    /**
     * 매너 지표가 처음 값(50)인 회원을 복원한다. 매너 지표와 상관없는 테스트 · 호출에서 쓴다.
     */
    public static Member restore(Long id, SocialProvider provider, String socialIdHash, Nickname nickname,
                                 BirthDate birthDate, Gender gender, MemberStatus status, Instant restrictedUntil,
                                 int completedCount, boolean marketingAgreed, Instant marketingChangedAt,
                                 Instant nicknameChangedAt, Long previousMemberId, Instant createdAt,
                                 Instant withdrawnAt) {
        return restore(id, provider, socialIdHash, nickname, birthDate, gender, status, restrictedUntil,
                completedCount, MannerScore.start(), marketingAgreed, marketingChangedAt, nicknameChangedAt,
                previousMemberId, createdAt, withdrawnAt);
    }

    /**
     * 탈퇴. 닉네임 · 생년월일 · 성별은 즉시 비우고, 소셜 식별값 해시는 재가입 확인용으로 남긴다 (G-09-2, 결정 A4-2).
     * 진행 중인 교환이 있어도 탈퇴할 수 있다 (결정 B5).
     */
    public void withdraw(Instant now) {
        if (isWithdrawn()) {
            throw new MemberAlreadyWithdrawnException(id);
        }
        this.nickname = null;
        this.birthDate = null;
        this.gender = null;
        this.status = MemberStatus.WITHDRAWN;
        this.withdrawnAt = now;
    }

    /**
     * 운영자가 기간 이용 제한을 적용한다 (P-05-01). 제한 중에는 보기만 되고 게시글 작성 · 교환 요청 · 메시지 · 약속이 막힌다.
     *
     * @param until 제한이 풀리는 시각 (7일 · 30일), 지금보다 뒤여야 한다
     * @throws MemberNotFoundException  탈퇴한 회원 (MEMBER_201)
     * @throws IllegalArgumentException 제한이 풀리는 시각이 지금이거나 지난 때
     */
    public void restrictUntil(Instant until, Instant now) {
        requireNotWithdrawn();
        if (until == null || !until.isAfter(now)) {
            throw new IllegalArgumentException("이용 제한이 풀리는 시각은 지금보다 뒤여야 합니다. until=" + until);
        }
        this.status = MemberStatus.RESTRICTED;
        this.restrictedUntil = until;
    }

    /**
     * 운영자가 영구 정지한다. 로그인할 수 없고 상대 화면에는 탈퇴한 회원과 같게 보인다 (A-03-1, P-05-01).
     *
     * @throws MemberNotFoundException 탈퇴한 회원 (MEMBER_201)
     */
    public void ban() {
        requireNotWithdrawn();
        this.status = MemberStatus.BANNED;
        this.restrictedUntil = null;
    }

    /**
     * 운영자가 기간 이용 제한 · 영구 정지를 해제한다. 제한이 아니었어도 이용 중으로 둔다.
     *
     * @throws MemberNotFoundException 탈퇴한 회원 (MEMBER_201)
     */
    public void liftRestriction() {
        requireNotWithdrawn();
        this.status = MemberStatus.ACTIVE;
        this.restrictedUntil = null;
    }

    /**
     * 탈퇴한 회원에게는 운영 조치를 하지 않는다. 조회와 같은 이유로 없는 회원처럼 답한다 (MB-2와 같음).
     */
    private void requireNotWithdrawn() {
        if (isWithdrawn()) {
            throw new MemberNotFoundException(id);
        }
    }

    /**
     * 교환 완료 횟수 +1. 자동 완료된 교환도 포함한다 (F-01-2, G-04-1, 결정 B7).
     */
    public void increaseCompletedCount() {
        this.completedCount++;
    }

    /**
     * 같은 소셜 계정으로 다시 가입할 수 있는 시각. 탈퇴 시각 + 7일 (A-03-1, 결정 A4-4).
     */
    public Instant rejoinAvailableAt() {
        if (!isWithdrawn()) {
            throw new IllegalStateException("탈퇴하지 않은 회원입니다. id=" + id);
        }
        return withdrawnAt.plus(REJOIN_WAITING_PERIOD);
    }

    /**
     * 마케팅 정보 수신 동의를 바꾼다 (G-06-1 · P-04-04). 같은 값이면 변경 일시를 그대로 둔다.
     * 변경 일시는 마지막으로 동의 · 철회한 시각이라, 같은 값을 다시 보내도 바뀌지 않아야 한다.
     */
    public void changeMarketingConsent(boolean agreed, Instant now) {
        if (this.marketingAgreed == agreed) {
            return;
        }
        this.marketingAgreed = agreed;
        this.marketingChangedAt = now;
    }

    /**
     * 다음에 닉네임을 바꿀 수 있는 시각. 닉네임은 30일에 한 번 바꿀 수 있다 (G-03-2).
     * 가입 때 정한 닉네임은 횟수에 넣지 않는다 (결정 D2).
     *
     * @return 지금 바꿀 수 있으면 null
     */
    public Instant nicknameChangeableAt(Instant now) {
        if (nicknameChangedAt == null) {
            return null;
        }
        Instant changeableAt = nicknameChangedAt.plus(NICKNAME_CHANGE_INTERVAL);
        return now.isBefore(changeableAt) ? changeableAt : null;
    }

    /**
     * 닉네임 수정 (MB-3). 영문 대소문자만 바꾸는 것도 변경으로 본다.
     *
     * @throws SameNicknameException          지금 닉네임과 똑같을 때 (MEMBER_104)
     * @throws NicknameChangeTooSoonException  마지막 변경 뒤 30일이 안 됐을 때 (MEMBER_103)
     */
    public void changeNickname(Nickname newNickname, Instant now) {
        if (newNickname.equals(nickname)) {
            throw new SameNicknameException();
        }
        Instant changeableAt = nicknameChangeableAt(now);
        if (changeableAt != null) {
            throw new NicknameChangeTooSoonException(changeableAt);
        }
        this.nickname = newNickname;
        this.nicknameChangedAt = now;
    }

    /**
     * 다른 사람에게 보이는 매너 지표 구간 이름 (F-06-1, 11/24). 숫자는 본인만 본다.
     *
     * @return 교환 0회면 지표 대신 안내 문구를 보여 주므로 null
     */
    public MannerTier mannerTier() {
        return hasMannerRecord() ? mannerScore.tier() : null;
    }

    /**
     * 본인 마이페이지 · 내 프로필에 보이는 매너 지표 숫자 (G-03-1). 구간 이름과 같은 규칙으로 교환 0회면 보여 주지 않는다.
     *
     * @return 0~100으로 자른 점수, 교환 0회면 null
     */
    public Integer displayedMannerScore() {
        return hasMannerRecord() ? mannerScore.displayed() : null;
    }

    /**
     * 교환 기록이 있어야 매너 지표를 보여 준다. 숫자와 구간 이름이 어긋나지 않게 한 곳에서 판단한다.
     */
    private boolean hasMannerRecord() {
        return completedCount > 0;
    }

    public boolean canRejoin(Instant now) {
        return !now.isBefore(rejoinAvailableAt());
    }

    public boolean isWithdrawn() {
        return status == MemberStatus.WITHDRAWN;
    }

    public boolean isBanned() {
        return status == MemberStatus.BANNED;
    }

    /**
     * 상대 화면에 탈퇴한 회원으로 보이는지. 영구 정지 회원도 탈퇴와 같게 보인다 (명세 MemberStatus.BANNED).
     */
    /**
     * 기간 이용 제한 중인지. 해제 일시가 지나면 상태를 따로 바꾸지 않아도 제한이 아닌 것으로 본다 (P-05-01).
     * 기간 제한은 항상 해제 일시가 있고(7일 · 30일, 영구는 BANNED), 해제 일시가 비어 있으면 제한이 아닌 것으로 본다.
     */
    public boolean isRestrictedAt(Instant now) {
        return status == MemberStatus.RESTRICTED && restrictedUntil != null && now.isBefore(restrictedUntil);
    }

    public boolean appearsWithdrawn() {
        return isWithdrawn() || isBanned();
    }

    public Long getId() {
        return id;
    }

    public SocialProvider getProvider() {
        return provider;
    }

    public String getSocialIdHash() {
        return socialIdHash;
    }

    /** 탈퇴하면 null */
    public Nickname getNickname() {
        return nickname;
    }

    /** 탈퇴하면 null */
    public BirthDate getBirthDate() {
        return birthDate;
    }

    /** 선택 입력이라 null 가능, 탈퇴하면 null */
    public Gender getGender() {
        return gender;
    }

    public MemberStatus getStatus() {
        return status;
    }

    public Instant getRestrictedUntil() {
        return restrictedUntil;
    }

    public int getCompletedCount() {
        return completedCount;
    }

    /**
     * 점수는 교환 완료 이벤트를 받아 저장소에서 바로 더하고(결정 C8), 도메인에서는 읽기만 한다.
     */
    public MannerScore getMannerScore() {
        return mannerScore;
    }

    public boolean isMarketingAgreed() {
        return marketingAgreed;
    }

    public Instant getMarketingChangedAt() {
        return marketingChangedAt;
    }

    public Instant getNicknameChangedAt() {
        return nicknameChangedAt;
    }

    public Long getPreviousMemberId() {
        return previousMemberId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getWithdrawnAt() {
        return withdrawnAt;
    }
}
