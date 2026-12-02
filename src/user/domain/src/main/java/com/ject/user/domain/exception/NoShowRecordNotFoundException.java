package com.ject.user.domain.exception;

import com.ject.common.core.exception.DomainException;

public class NoShowRecordNotFoundException extends DomainException {

    public NoShowRecordNotFoundException(Long noShowId) {
        super(NoShowErrorCode.NO_SHOW_NOT_FOUND, "인정된 노쇼 기록을 찾을 수 없습니다. noShowId=" + noShowId);
    }
}
