package com.ject.user.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.member.MemberRestricted;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.user.application.service.MemberOpsService;
import com.ject.user.application.service.OperationNoticeSender;
import com.ject.user.domain.domain.BirthDate;
import com.ject.user.domain.domain.Gender;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.Nickname;
import com.ject.user.domain.domain.RefreshToken;
import com.ject.user.domain.domain.SocialProvider;
import com.ject.user.domain.exception.MemberNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemberOpsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");
    private static final Instant JOINED_AT = Instant.parse("2026-11-01T03:00:00Z");
    private static final Instant UNTIL = NOW.plusSeconds(7 * 24 * 60 * 60);

    private FakeMemberRepository memberRepository;
    private FakeRefreshTokenRepository refreshTokenRepository;
    private List<Object> publishedEvents;
    private MemberOpsService memberOpsService;

    @BeforeEach
    void setUp() {
        memberRepository = new FakeMemberRepository();
        refreshTokenRepository = new FakeRefreshTokenRepository();
        publishedEvents = new ArrayList<>();
        memberOpsService = new MemberOpsService(memberRepository, refreshTokenRepository,
                new OperationNoticeSender(publishedEvents::add), publishedEvents::add,
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
    }

    @Test
    @DisplayName("기간 이용 제한은 상태와 해제 일시를 저장하고 운영 안내 알림을 보낸다")
    void restrict() {
        // given
        Long memberId = saveMember("쿠로미덕후");

        // when
        memberOpsService.restrict(memberId, UNTIL);

        // then
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberStatus.RESTRICTED, member.getStatus());
        assertEquals(UNTIL, member.getRestrictedUntil());
        assertTrue(member.isRestrictedAt(NOW));
        assertEquals(OperationNoticeKind.RESTRICTED.name(), noticeKindOf(memberId));
    }

    @Test
    @DisplayName("제한 · 정지는 확정 약속을 취소할 수 있게 MemberRestricted를 발행한다")
    void publishesMemberRestricted() {
        // given
        Long restrictedId = saveMember("쿠로미덕후");
        Long bannedId = saveMember("하치와레러버");

        // when
        memberOpsService.restrict(restrictedId, UNTIL);
        memberOpsService.ban(bannedId);

        // then
        assertEquals(new MemberRestricted(restrictedId, UNTIL, false, NOW), restrictionEventOf(restrictedId));
        assertEquals(new MemberRestricted(bannedId, null, true, NOW), restrictionEventOf(bannedId));
    }

    @Test
    @DisplayName("제한 해제는 취소한 약속을 되살리지 않아 MemberRestricted를 발행하지 않는다")
    void liftRestrictionPublishesNoRestrictionEvent() {
        // given
        Long memberId = saveMember("쿠로미덕후");
        memberOpsService.restrict(memberId, UNTIL);
        publishedEvents.clear();

        // when
        memberOpsService.liftRestriction(memberId);

        // then
        assertNull(restrictionEventOf(memberId));
        assertEquals(OperationNoticeKind.RESTRICTION_LIFTED.name(), noticeKindOf(memberId));
    }

    @Test
    @DisplayName("기간 이용 제한은 로그인을 막지 않아 리프레시 토큰을 지우지 않는다")
    void restrictKeepsTokens() {
        // given
        Long memberId = saveMember("쿠로미덕후");
        saveRefreshToken(memberId);

        // when
        memberOpsService.restrict(memberId, UNTIL);

        // then
        assertTrue(refreshTokenRepository.findByDeviceId("device-" + memberId).isPresent());
    }

    @Test
    @DisplayName("해제 일시가 지금이거나 지난 때면 제한하지 않는다")
    void restrictWithPastUntil() {
        // given
        Long memberId = saveMember("쿠로미덕후");

        // when · then
        assertThrows(IllegalArgumentException.class, () -> memberOpsService.restrict(memberId, NOW));
        assertEquals(MemberStatus.ACTIVE, memberRepository.findById(memberId).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("영구 정지는 상태를 바꾸고 리프레시 토큰을 지워 재발급도 막는다")
    void ban() {
        // given
        Long memberId = saveMember("쿠로미덕후");
        saveRefreshToken(memberId);

        // when
        memberOpsService.ban(memberId);

        // then
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberStatus.BANNED, member.getStatus());
        assertNull(member.getRestrictedUntil());
        assertTrue(refreshTokenRepository.findByDeviceId("device-" + memberId).isEmpty());
        assertEquals(OperationNoticeKind.BANNED.name(), noticeKindOf(memberId));
    }

    @Test
    @DisplayName("해제하면 이용 중으로 돌리고 해제 일시를 비운다")
    void liftRestriction() {
        // given
        Long memberId = saveMember("쿠로미덕후");
        memberOpsService.restrict(memberId, UNTIL);
        publishedEvents.clear();

        // when
        memberOpsService.liftRestriction(memberId);

        // then
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberStatus.ACTIVE, member.getStatus());
        assertNull(member.getRestrictedUntil());
        assertEquals(OperationNoticeKind.RESTRICTION_LIFTED.name(), noticeKindOf(memberId));
    }

    @Test
    @DisplayName("경고는 상태를 바꾸지 않고 경고 알림만 보낸다")
    void warn() {
        // given
        Long memberId = saveMember("쿠로미덕후");

        // when
        memberOpsService.warn(memberId);

        // then
        assertEquals(MemberStatus.ACTIVE, memberRepository.findById(memberId).orElseThrow().getStatus());
        assertEquals(OperationNoticeKind.WARNED.name(), noticeKindOf(memberId));
    }

    @Test
    @DisplayName("경고 취소도 상태를 바꾸지 않고 알림만 보낸다")
    void cancelWarning() {
        Long memberId = saveMember("쿠로미덕후");

        memberOpsService.cancelWarning(memberId);

        assertEquals(MemberStatus.ACTIVE, memberRepository.findById(memberId).orElseThrow().getStatus());
        assertEquals(OperationNoticeKind.WARNING_CANCELED.name(), noticeKindOf(memberId));
    }

    @Test
    @DisplayName("없는 회원 · 탈퇴한 회원에게는 조치하지 않는다 (MEMBER_201)")
    void withdrawnOrMissingMember() {
        // given
        Long withdrawnId = saveMember("탈퇴할사람");
        Member withdrawn = memberRepository.findById(withdrawnId).orElseThrow();
        withdrawn.withdraw(NOW);
        memberRepository.save(withdrawn);

        // when · then
        assertThrows(MemberNotFoundException.class, () -> memberOpsService.ban(withdrawnId));
        assertThrows(MemberNotFoundException.class, () -> memberOpsService.restrict(withdrawnId, UNTIL));
        assertThrows(MemberNotFoundException.class, () -> memberOpsService.ban(999L));
        assertThrows(MemberNotFoundException.class, () -> memberOpsService.warn(withdrawnId));
        assertThrows(MemberNotFoundException.class, () -> memberOpsService.warn(999L));
        assertThrows(MemberNotFoundException.class, () -> memberOpsService.cancelWarning(withdrawnId));
        assertTrue(publishedEvents.isEmpty());
    }

    private MemberRestricted restrictionEventOf(Long memberId) {
        return publishedEvents.stream()
                .filter(MemberRestricted.class::isInstance)
                .map(MemberRestricted.class::cast)
                .filter(event -> event.memberId().equals(memberId))
                .findFirst()
                .orElse(null);
    }

    /**
     * 조치 1건이 보낸 운영 안내를 찾는다. 제한 · 정지는 {@link MemberRestricted}도 함께 발행한다.
     */
    private String noticeKindOf(Long memberId) {
        List<NotificationRequested> notices = publishedEvents.stream()
                .filter(NotificationRequested.class::isInstance)
                .map(NotificationRequested.class::cast)
                .toList();
        assertEquals(1, notices.size());
        NotificationRequested event = notices.getFirst();
        assertEquals(NotificationType.OPERATION_NOTICE, event.type());
        assertEquals(List.of(memberId), event.receiverIds());
        assertNull(event.senderId());
        assertEquals(new NotificationRequested.Target(NotificationTargetType.MY_PROFILE, memberId), event.target());
        return event.params().get(NotificationRequested.OPERATION_NOTICE_KIND);
    }

    private Long saveMember(String nickname) {
        Member member = Member.restore(null, SocialProvider.KAKAO, "hash-" + nickname, new Nickname(nickname),
                new BirthDate(LocalDate.of(2001, 3, 15)), Gender.FEMALE, MemberStatus.ACTIVE, null, 0, false,
                JOINED_AT, null, null, JOINED_AT, null);
        return memberRepository.save(member).getId();
    }

    private void saveRefreshToken(Long memberId) {
        refreshTokenRepository.save(RefreshToken.issue(memberId, "device-" + memberId, "hash-" + memberId, NOW));
    }
}
