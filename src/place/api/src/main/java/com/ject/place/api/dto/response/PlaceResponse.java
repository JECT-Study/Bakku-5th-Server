package com.ject.place.api.dto.response;

import com.ject.place.application.dto.PlaceResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "장소")
public record PlaceResponse(
        @Schema(description = "장소 이름. 주소 결과는 도로명 주소(없으면 지번 주소). 게시글 · 약속의 place.name에 그대로 넣는다",
                example = "강남역 2호선")
        String name,

        @Schema(description = "분류. 주소 결과이거나 없으면 null", example = "교통,수송>지하철,전철")
        String category,

        @Schema(description = "지번 주소. 게시글의 place.regionName에 그대로 넣는다. 없으면 null",
                example = "서울특별시 강남구 역삼동 858")
        String address,

        @Schema(description = "도로명 주소. 없으면 null", example = "서울특별시 강남구 강남대로 396")
        String roadAddress,

        @Schema(description = "위도", example = "37.4979517")
        double lat,

        @Schema(description = "경도", example = "127.0276988")
        double lng
) {

    public static PlaceResponse from(PlaceResult result) {
        return new PlaceResponse(result.name(), result.category(), result.address(), result.roadAddress(),
                result.lat(), result.lng());
    }
}
