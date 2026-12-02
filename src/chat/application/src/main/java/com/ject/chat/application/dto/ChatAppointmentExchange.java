package com.ject.chat.application.dto;

/**
 * 약속 ID와 그 약속이 속한 교환 ID (#204, R1)
 */
public record ChatAppointmentExchange(Long appointmentId, Long exchangeId) {
}
