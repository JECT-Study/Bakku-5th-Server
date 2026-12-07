package com.ject.place.domain.exception;

import com.ject.common.core.exception.DomainException;

public class PlaceSearchUnavailableException extends DomainException {

    public PlaceSearchUnavailableException(Throwable cause) {
        super(PlaceErrorCode.PLACE_SEARCH_UNAVAILABLE, PlaceErrorCode.PLACE_SEARCH_UNAVAILABLE.getMessage(), cause);
    }
}
