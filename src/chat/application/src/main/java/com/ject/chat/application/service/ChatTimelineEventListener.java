package com.ject.chat.application.service;

import com.ject.common.event.exchange.AppointmentCanceled;
import com.ject.common.event.exchange.AppointmentConfirmed;
import com.ject.common.event.exchange.AppointmentProposalResolved;
import com.ject.common.event.exchange.AppointmentProposed;
import com.ject.common.event.exchange.ExchangeConfirmationOpened;
import com.ject.common.event.exchange.ExchangeNewItemUpdated;
import com.ject.common.event.exchange.ExchangeTimelineCompleted;
import com.ject.common.event.post.PostDeleted;
import com.ject.common.event.post.PostUpdated;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * exchange·post 의미 이벤트를 원본 Command 커밋 뒤({@code AFTER_COMMIT}) 받아 {@link ChatTimelineMessageService}의
 * 별도 chat 트랜잭션으로 넘기는 얇은 진입점이다 (#204). {@code ChatTimelineMessageService}를 직접 호출해 같은
 * bean 내부 호출로 그 서비스의 {@code @Transactional} 프록시를 우회하지 않는다.
 */
@Component
@RequiredArgsConstructor
public class ChatTimelineEventListener {

    private final ChatTimelineMessageService chatTimelineMessageService;

    @TransactionalEventListener
    public void onAppointmentProposed(AppointmentProposed event) {
        chatTimelineMessageService.createAppointmentProposal(event);
    }

    @TransactionalEventListener
    public void onAppointmentProposalResolved(AppointmentProposalResolved event) {
        chatTimelineMessageService.resolveAppointmentProposal(event);
    }

    @TransactionalEventListener
    public void onAppointmentConfirmed(AppointmentConfirmed event) {
        chatTimelineMessageService.confirmAppointment(event);
    }

    @TransactionalEventListener
    public void onAppointmentCanceled(AppointmentCanceled event) {
        chatTimelineMessageService.cancelAppointment(event);
    }

    @TransactionalEventListener
    public void onExchangeTimelineCompleted(ExchangeTimelineCompleted event) {
        chatTimelineMessageService.completeExchangeTimeline(event);
    }

    @TransactionalEventListener
    public void onExchangeConfirmationOpened(ExchangeConfirmationOpened event) {
        chatTimelineMessageService.openExchangeConfirmation(event);
    }

    @TransactionalEventListener
    public void onExchangeNewItemUpdated(ExchangeNewItemUpdated event) {
        chatTimelineMessageService.updateNewItem(event);
    }

    @TransactionalEventListener
    public void onPostUpdated(PostUpdated event) {
        chatTimelineMessageService.updateTargetPost(event);
    }

    @TransactionalEventListener
    public void onPostDeleted(PostDeleted event) {
        chatTimelineMessageService.deleteTargetPost(event);
    }
}
