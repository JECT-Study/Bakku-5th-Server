package com.ject.place.api.controller.api;

import com.ject.common.web.response.ApiResponse;
import com.ject.place.api.dto.response.PlaceSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Place", description = "장소 검색")
@RequestMapping("/api/v1/places")
public interface PlaceApi {

    @Operation(summary = "장소 검색",
            description = "역 · 가게 등 장소(네이버 지역 검색, 최대 5개)를 줍니다. 장소가 없으면 주소 검색(Geocoding, 최대 5개) 결과를 줍니다. "
                    + "다음 페이지는 없습니다. 교환 장소(게시글)와 약속 장소를 고를 때 씁니다.")
    @GetMapping("/search")
    ApiResponse<PlaceSearchResponse> searchPlaces(
            @Parameter(description = "검색어 2~30자", example = "강남역")
            @RequestParam("query") @NotBlank @Size(min = 2, max = 30) String query);
}
