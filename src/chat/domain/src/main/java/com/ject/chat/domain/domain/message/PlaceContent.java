package com.ject.chat.domain.domain.message;

/**
 * PLACE 메시지 내용 (이름 공백 아닌 1~100자, 주소 선택 최대 255자, 위도 -90~90, 경도 -180~180)
 */
public record PlaceContent(String name, String address, double latitude, double longitude)
        implements ChatMessageContent {

    private static final int NAME_MAX_LENGTH = 100;
    private static final int ADDRESS_MAX_LENGTH = 255;
    private static final double MIN_LATITUDE = -90;
    private static final double MAX_LATITUDE = 90;
    private static final double MIN_LONGITUDE = -180;
    private static final double MAX_LONGITUDE = 180;

    public PlaceContent {
        if (name == null || name.isBlank() || name.length() > NAME_MAX_LENGTH) {
            throw new IllegalArgumentException("PLACE 메시지는 공백이 아닌 1~100자 이름이 필요합니다.");
        }
        if (address != null && address.length() > ADDRESS_MAX_LENGTH) {
            throw new IllegalArgumentException("PLACE 메시지의 주소는 최대 255자입니다.");
        }
        if (!isWithinRange(latitude, MIN_LATITUDE, MAX_LATITUDE)) {
            throw new IllegalArgumentException("PLACE 메시지의 위도는 -90~90이어야 합니다.");
        }
        if (!isWithinRange(longitude, MIN_LONGITUDE, MAX_LONGITUDE)) {
            throw new IllegalArgumentException("PLACE 메시지의 경도는 -180~180이어야 합니다.");
        }
    }

    private static boolean isWithinRange(double value, double min, double max) {
        return !Double.isNaN(value) && !Double.isInfinite(value) && value >= min && value <= max;
    }
}
