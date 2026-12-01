package com.ject.user.domain.exception;

import com.ject.common.core.exception.DomainException;

/**
 * 조치에 필요한 값이 없을 때. 회원 조치인데 대상 회원을 알 수 없거나, 기간 제한인데 해제 일시가 없는 때다.
 */
public class InvalidReportResolutionException extends DomainException {

    public InvalidReportResolutionException(String reason) {
        super(ReportErrorCode.INVALID_REPORT_RESOLUTION, reason);
    }
}
