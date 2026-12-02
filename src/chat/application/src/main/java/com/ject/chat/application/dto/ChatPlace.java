package com.ject.chat.application.dto;

/**
 * STOMP·REST 요청의 PLACE 필드를 domain {@code PlaceContent} 생성에 필요한 값만으로 옮긴 전달용 DTO
 */
public record ChatPlace(
        String name,
        String address,
        double latitude,
        double longitude
) {
}
