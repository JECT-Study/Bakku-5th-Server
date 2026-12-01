package com.ject.exchange.application.contract;

/**
 * 약속 ID와 그 약속이 속한 교환 ID (#204, R1)
 */
public record AppointmentExchangeId(Long appointmentId, Long exchangeId) {
}
