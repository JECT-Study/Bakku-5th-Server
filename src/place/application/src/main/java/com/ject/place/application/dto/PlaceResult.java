package com.ject.place.application.dto;

public record PlaceResult(
        String name,
        String category,
        String address,
        String roadAddress,
        double lat,
        double lng
) {
}
