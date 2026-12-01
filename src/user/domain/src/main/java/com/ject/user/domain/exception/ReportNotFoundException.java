package com.ject.user.domain.exception;

import com.ject.common.core.exception.DomainException;

public class ReportNotFoundException extends DomainException {

    public ReportNotFoundException(Long reportId) {
        super(ReportErrorCode.REPORT_NOT_FOUND, "신고를 찾을 수 없습니다. id=" + reportId);
    }
}
