package com.ject.exchange.application.event;

import com.ject.common.event.member.MemberRestricted;
import com.ject.exchange.application.service.command.RestrictedMemberAppointmentService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ExchangeMemberRestrictedListener {

    private static final Logger log = LoggerFactory.getLogger(ExchangeMemberRestrictedListener.class);

    private final RestrictedMemberAppointmentService restrictedMemberAppointmentService;

    @TransactionalEventListener
    public void handle(MemberRestricted event) {
        try {
            restrictedMemberAppointmentService.cancelConfirmedAppointments(event.memberId(), event.restrictedAt());
        } catch (RuntimeException e) {
            log.error("제한 회원 약속 취소 실패. memberId={}", event.memberId(), e);
        }
    }
}
