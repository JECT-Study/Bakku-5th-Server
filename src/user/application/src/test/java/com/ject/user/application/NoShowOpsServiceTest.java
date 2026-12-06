package com.ject.user.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.user.application.service.MemberOpsService;
import com.ject.user.application.service.NoShowOpsService;
import com.ject.user.application.service.OperationNoticeSender;
import com.ject.user.domain.domain.BirthDate;
import com.ject.user.domain.domain.Gender;
import com.ject.user.domain.domain.MannerScore;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.Nickname;
import com.ject.user.domain.domain.NoShowRecord;
import com.ject.user.domain.domain.SocialProvider;
import com.ject.user.domain.exception.MemberNotFoundException;
import com.ject.user.domain.exception.NoShowRecordNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoShowOpsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");
    private static final Instant JOINED_AT = Instant.parse("2026-11-01T03:00:00Z");

    private FakeMemberRepository memberRepository;
    private FakeNoShowRecordRepository noShowRecordRepository;
    private List<Object> publishedEvents;
    private NoShowOpsService noShowOpsService;
    private Long memberId;

    @BeforeEach
    void setUp() {
        memberRepository = new FakeMemberRepository();
        noShowRecordRepository = new FakeNoShowRecordRepository();
        publishedEvents = new ArrayList<>();
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        OperationNoticeSender noticeSender = new OperationNoticeSender(publishedEvents::add);
        MemberOpsService memberOpsService = new MemberOpsService(memberRepository, new FakeRefreshTokenRepository(),
                noticeSender, event -> { }, serviceTime);
        noShowOpsService = new NoShowOpsService(noShowRecordRepository, memberRepository, memberOpsService,
                noticeSender, serviceTime);
        memberId = saveMember("쿠로미덕후");
    }

    @Test
    @DisplayName("노쇼를 인정하면 매너 지표를 10 내리고 본인에게 알린다")
    void confirm() {
        // given · when
        noShowOpsService.confirm(memberId, 412L, "채팅 기록 확인");

        // then
        assertEquals(MannerScore.START + MannerScore.NO_SHOW_POINTS, mannerScoreOf(memberId));
        NoShowRecord record = noShowRecordRepository.findByMemberIdAndAppointmentId(memberId, 412L).orElseThrow();
        assertTrue(record.isActive());
        assertEquals(NOW, record.getConfirmedAt());
        assertEquals("채팅 기록 확인", record.getMemo());
        assertEquals(List.of(OperationNoticeKind.NO_SHOW_RECORDED.name()), noticeKinds());
    }

    @Test
    @DisplayName("같은 약속을 다시 인정해도 더 깎지 않는다")
    void confirm_sameAppointmentTwice() {
        // given
        noShowOpsService.confirm(memberId, 412L, null);

        // when
        noShowOpsService.confirm(memberId, 412L, null);

        // then
        assertEquals(MannerScore.START + MannerScore.NO_SHOW_POINTS, mannerScoreOf(memberId));
        assertEquals(List.of(OperationNoticeKind.NO_SHOW_RECORDED.name()), noticeKinds());
    }

    @Test
    @DisplayName("90일 안에 2회면 7일 이용을 제한한다")
    void confirm_secondInWindow() {
        // given
        noShowOpsService.confirm(memberId, 412L, null);

        // when
        noShowOpsService.confirm(memberId, 413L, null);

        // then
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberStatus.RESTRICTED, member.getStatus());
        assertEquals(NOW.plus(Duration.ofDays(7)), member.getRestrictedUntil());
        assertEquals(List.of(OperationNoticeKind.NO_SHOW_RECORDED.name(), OperationNoticeKind.NO_SHOW_RECORDED.name(),
                OperationNoticeKind.RESTRICTED.name()), noticeKinds());
    }

    @Test
    @DisplayName("90일 안에 3회면 30일 이용을 제한한다")
    void confirm_thirdInWindow() {
        // given
        noShowOpsService.confirm(memberId, 412L, null);
        noShowOpsService.confirm(memberId, 413L, null);

        // when
        noShowOpsService.confirm(memberId, 414L, null);

        // then
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertEquals(NOW.plus(Duration.ofDays(30)), member.getRestrictedUntil());
        assertEquals(MannerScore.START + MannerScore.NO_SHOW_POINTS * 3, mannerScoreOf(memberId));
    }

    @Test
    @DisplayName("90일보다 오래된 인정은 누적에서 세지 않는다")
    void confirm_outsideWindow() {
        // given
        noShowRecordRepository.saveIfAbsent(
                NoShowRecord.confirm(memberId, 400L, null, NOW.minus(Duration.ofDays(91))));

        // when
        noShowOpsService.confirm(memberId, 412L, null);

        // then
        Member member = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberStatus.ACTIVE, member.getStatus());
        assertNull(member.getRestrictedUntil());
    }

    @Test
    @DisplayName("영구 정지된 회원은 기간 제한으로 내리지 않는다")
    void confirm_bannedMemberKeepsBan() {
        // given
        Member member = memberRepository.findById(memberId).orElseThrow();
        member.ban();
        memberRepository.save(member);
        noShowOpsService.confirm(memberId, 412L, null);

        // when
        noShowOpsService.confirm(memberId, 413L, null);

        // then
        Member banned = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberStatus.BANNED, banned.getStatus());
        assertNull(banned.getRestrictedUntil());
    }

    @Test
    @DisplayName("이미 더 긴 제한이 걸려 있으면 해제일을 앞당기지 않는다")
    void confirm_keepsLongerRestriction() {
        // given
        Instant longer = NOW.plus(Duration.ofDays(30));
        Member member = memberRepository.findById(memberId).orElseThrow();
        member.restrictUntil(longer, NOW);
        memberRepository.save(member);
        noShowOpsService.confirm(memberId, 412L, null);

        // when
        noShowOpsService.confirm(memberId, 413L, null);

        // then
        assertEquals(longer, memberRepository.findById(memberId).orElseThrow().getRestrictedUntil());
    }

    @Test
    @DisplayName("인정을 취소하면 매너 지표를 되돌리고 본인에게 알린다")
    void cancel() {
        // given
        noShowOpsService.confirm(memberId, 412L, null);
        Long noShowId = noShowRecordRepository.findByMemberIdAndAppointmentId(memberId, 412L).orElseThrow().getId();
        publishedEvents.clear();

        // when
        noShowOpsService.cancel(memberId, noShowId);

        // then
        assertEquals(MannerScore.START, mannerScoreOf(memberId));
        assertFalse(noShowRecordRepository.findByMemberIdAndAppointmentId(memberId, 412L).orElseThrow().isActive());
        assertEquals(List.of(OperationNoticeKind.NO_SHOW_CANCELED.name()), noticeKinds());
    }

    @Test
    @DisplayName("취소한 뒤 같은 약속을 다시 인정하면 다시 깎는다")
    void confirm_afterCancel() {
        // given
        noShowOpsService.confirm(memberId, 412L, null);
        Long noShowId = noShowRecordRepository.findByMemberIdAndAppointmentId(memberId, 412L).orElseThrow().getId();
        noShowOpsService.cancel(memberId, noShowId);

        // when
        noShowOpsService.confirm(memberId, 412L, null);

        // then
        assertEquals(MannerScore.START + MannerScore.NO_SHOW_POINTS, mannerScoreOf(memberId));
        assertTrue(noShowRecordRepository.findByMemberIdAndAppointmentId(memberId, 412L).orElseThrow().isActive());
    }

    @Test
    @DisplayName("인정된 기록이 아니면 NOSHOW_001")
    void cancel_notFound() {
        // given · when · then
        assertThrows(NoShowRecordNotFoundException.class, () -> noShowOpsService.cancel(memberId, 999L));
    }

    @Test
    @DisplayName("없는 회원 · 탈퇴한 회원은 조치하지 않는다")
    void withdrawnMember() {
        // given
        Long withdrawnId = saveMember("하치와레러버");
        Member withdrawn = memberRepository.findById(withdrawnId).orElseThrow();
        withdrawn.withdraw(NOW);
        memberRepository.save(withdrawn);

        // when · then
        assertThrows(MemberNotFoundException.class, () -> noShowOpsService.confirm(withdrawnId, 412L, null));
        assertThrows(MemberNotFoundException.class, () -> noShowOpsService.confirm(999L, 412L, null));
        assertThrows(MemberNotFoundException.class, () -> noShowOpsService.cancel(withdrawnId, 1L));
        assertTrue(publishedEvents.isEmpty());
    }

    private int mannerScoreOf(Long id) {
        return memberRepository.findById(id).orElseThrow().getMannerScore().value();
    }

    private List<String> noticeKinds() {
        return publishedEvents.stream()
                .map(NotificationRequested.class::cast)
                .map(event -> event.params().get(NotificationRequested.OPERATION_NOTICE_KIND))
                .toList();
    }

    private Long saveMember(String nickname) {
        Member member = Member.restore(null, SocialProvider.KAKAO, "hash-" + nickname, new Nickname(nickname),
                new BirthDate(LocalDate.of(2001, 3, 15)), Gender.FEMALE, MemberStatus.ACTIVE, null, 0, false,
                JOINED_AT, null, null, JOINED_AT, null);
        return memberRepository.save(member).getId();
    }
}
