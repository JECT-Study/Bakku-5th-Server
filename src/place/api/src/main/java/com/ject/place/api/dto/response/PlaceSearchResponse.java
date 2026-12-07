package com.ject.place.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "장소 검색 결과")
public record PlaceSearchResponse(
        @Schema(description = "찾은 장소. 지역 검색 결과(정확도순), 없으면 주소 결과. 최대 5개. 둘 다 없으면 빈 배열")
        List<PlaceResponse> places
) {
}
