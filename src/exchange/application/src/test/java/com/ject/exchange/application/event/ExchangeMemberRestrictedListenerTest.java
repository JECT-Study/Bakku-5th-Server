package com.ject.exchange.application.event;

import com.ject.common.event.member.MemberRestricted;
import com.ject.exchange.application.service.command.RestrictedMemberAppointmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ExchangeMemberRestrictedListenerTest {

    private static final Long MEMBER_ID = 100L;
    private static final Instant RESTRICTED_AT = Instant.parse("2026-12-05T03:00:00Z");

    @Test
    @DisplayName("기간 제한·영구 제한·노쇼 제한 이벤트 값을 같은 취소 서비스로 전달한다")
    void handle_allRestrictionKinds_delegateMemberAndRestrictedAt() {
        CapturingService service = new CapturingService();
        ExchangeMemberRestrictedListener listener = new ExchangeMemberRestrictedListener(service);

        listener.handle(new MemberRestricted(MEMBER_ID, RESTRICTED_AT.plusSeconds(1), false, RESTRICTED_AT));
        listener.handle(new MemberRestricted(MEMBER_ID, null, true, RESTRICTED_AT.plusSeconds(2)));
        listener.handle(new MemberRestricted(MEMBER_ID, RESTRICTED_AT.plusSeconds(3), false, RESTRICTED_AT.plusSeconds(3)));

        assertEquals(List.of(new Invocation(MEMBER_ID, RESTRICTED_AT),
                new Invocation(MEMBER_ID, RESTRICTED_AT.plusSeconds(2)),
                new Invocation(MEMBER_ID, RESTRICTED_AT.plusSeconds(3))), service.invocations);
    }

    @Test
    @DisplayName("제한 회원 약속 취소 실패는 원본 제한 흐름으로 전파하지 않는다")
    void handle_serviceFailure_doesNotPropagate() {
        RestrictedMemberAppointmentService failingService = new RestrictedMemberAppointmentService(null, null, null) {
            @Override
            public void cancelConfirmedAppointments(Long memberId, Instant restrictedAt) {
                throw new IllegalStateException("약속 취소 실패");
            }
        };
        ExchangeMemberRestrictedListener listener = new ExchangeMemberRestrictedListener(failingService);

        assertDoesNotThrow(() -> listener.handle(new MemberRestricted(MEMBER_ID, null, true, RESTRICTED_AT)));
    }

    private static final class CapturingService extends RestrictedMemberAppointmentService {

        private final List<Invocation> invocations = new ArrayList<>();

        private CapturingService() {
            super(null, null, null);
        }

        @Override
        public void cancelConfirmedAppointments(Long memberId, Instant restrictedAt) {
            invocations.add(new Invocation(memberId, restrictedAt));
        }
    }

    private record Invocation(Long memberId, Instant restrictedAt) {
    }
}
