package com.ject.place.api.exception;

import com.ject.common.web.exception.BaseExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.ject.place.api")
public class PlaceExceptionHandler extends BaseExceptionHandler {
}
