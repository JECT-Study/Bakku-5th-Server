package com.ject.post.api.dto.request;

import com.ject.post.application.dto.command.CreatePostCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "희망 장소")
public record PlaceRequest(
        @Schema(description = "위도 (-90 ~ 90)", example = "37.5563")
        @NotNull @DecimalMin("-90") @DecimalMax("90")
        Double lat,

        @Schema(description = "경도 (-180 ~ 180)", example = "126.9236")
        @NotNull @DecimalMin("-180") @DecimalMax("180")
        Double lng,

        @Schema(description = "1~100자. 장소 검색으로 고른 장소 이름", example = "스타벅스 홍대동교점")
        @NotBlank @Size(max = 100)
        String name,

        @Schema(description = "1~100자. 장소 검색 결과의 지번 주소(address)를 그대로 넣는다",
                example = "서울특별시 마포구 동교동 165-8")
        @NotBlank @Size(max = 100)
        String regionName,

        @Schema(description = "상세 주소 0~50자. 선택. 비었거나 공백뿐이면 없음(null)으로 저장", example = "AK플라자 주변")
        @Size(max = 50)
        String memo
) {

    public CreatePostCommand.PlaceCommand toCommand() {
        return new CreatePostCommand.PlaceCommand(lat, lng, name, regionName, memo);
    }
}
