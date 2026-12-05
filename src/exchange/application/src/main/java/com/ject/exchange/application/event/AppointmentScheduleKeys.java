package com.ject.exchange.application.event;

/**
 * 약속별 예약 알림 키를 용도별로 만드는 책임만 맡는다. 호출부가 같은 약속 ID로 항상 같은 키를 쓰게 해
 * 예약 저장의 {@code (schedule_key, receiver_id)} upsert · 취소가 멱등하게 동작한다 (#222)
 */
public final class AppointmentScheduleKeys {

    private static final String REMINDER_PREFIX = "appointment-reminder:";
    private static final String CONFIRMATION_PREFIX = "exchange-confirmation:";
    private static final String CONFIRMATION_REMINDER_PREFIX = "exchange-confirmation-reminder:";
    private static final String AUTO_COMPLETE_SOON_PREFIX = "auto-complete-soon:";

    private AppointmentScheduleKeys() {
    }

    /**
     * 약속 시각 30분 전 사전 알림 예약 키
     */
    public static String reminderKey(Long appointmentId) {
        return REMINDER_PREFIX + appointmentId;
    }

    /**
     * 약속·확정 시각 30분 뒤 교환 확인 예약 키
     */
    public static String confirmationKey(Long appointmentId) {
        return CONFIRMATION_PREFIX + appointmentId;
    }

    /**
     * 교환 확인 질문 개시 + 24시간 미응답 리마인드 예약 키 (#249)
     */
    public static String confirmationReminderKey(Long appointmentId) {
        return CONFIRMATION_REMINDER_PREFIX + appointmentId;
    }

    /**
     * 교환 확인 질문 개시 + 48시간 자동 완료 예고 예약 키 (#249)
     */
    public static String autoCompleteSoonKey(Long appointmentId) {
        return AUTO_COMPLETE_SOON_PREFIX + appointmentId;
    }
}
