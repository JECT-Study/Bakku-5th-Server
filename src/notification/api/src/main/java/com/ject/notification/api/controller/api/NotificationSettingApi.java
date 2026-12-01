package com.ject.notification.api.controller.api;

import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.response.ApiResponse;
import com.ject.notification.api.dto.request.NotificationSettingUpdateRequest;
import com.ject.notification.api.dto.response.NotificationSettingListResponse;
import com.ject.notification.api.dto.response.NotificationSettingResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@Tag(name = "NotificationSetting", description = "알림 설정")
@RequestMapping("/api/v1/members/me/notification-settings")
public interface NotificationSettingApi {

    @Operation(summary = "NT-5 알림 설정 조회",
            description = "설정 > 알림의 토글 6종입니다. 한 번도 바꾸지 않은 토글은 켜짐 · changedAt null로 옵니다. "
                    + "꺼도 앱 안 알림 목록에는 쌓이고 푸시만 보내지 않습니다. "
                    + "MARKETING은 MB-7(마케팅 정보 수신 동의)과 같은 값이라 어느 쪽으로 바꿔도 같이 바뀝니다.")
    @GetMapping
    ApiResponse<NotificationSettingListResponse> getSettings(@LoginMember Long memberId);

    @Operation(summary = "NT-6 알림 설정 변경",
            description = "누르면 바로 저장합니다. 같은 값으로 다시 보내면 changedAt을 바꾸지 않습니다. "
                    + "위시리스트 키워드 · 지금 바로 교환 반복은 보내는 알림이 아직 없어 저장만 됩니다. "
                    + "운영 안내(경고 · 이용 제한 등)는 토글이 없어 항상 보냅니다. "
                    + "에러: COMMON_001 type · enabled 누락 · COMMON_002 알 수 없는 type")
    @PatchMapping
    ApiResponse<NotificationSettingResponse> updateSetting(@LoginMember Long memberId,
                                                           @Valid @RequestBody NotificationSettingUpdateRequest request);
}
