package com.ject.common.event.exchange;

/**
 * 약속 제안이 확정 전에 끝난 사유 (#204)
 */
public enum AppointmentProposalResolution {

    /**
     * 제안자가 제안을 철회함
     */
    WITHDRAWN,

    /**
     * 상대가 제안을 거절함 (자동 거절 포함)
     */
    REJECTED
}
