package com.ject.chat.application.dto;

public record PlaceMessageContentResult(String name, String address, double latitude, double longitude)
        implements ChatMessageContentResult {
}
