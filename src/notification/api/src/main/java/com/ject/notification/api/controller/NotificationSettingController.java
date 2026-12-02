package com.ject.notification.api.controller;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.response.ApiResponse;
import com.ject.notification.api.controller.api.NotificationSettingApi;
import com.ject.notification.api.dto.enums.NotificationSettingType;
import com.ject.notification.api.dto.request.NotificationSettingUpdateRequest;
import com.ject.notification.api.dto.response.NotificationSettingListResponse;
import com.ject.notification.api.dto.response.NotificationSettingResponse;
import com.ject.notification.application.dto.NotificationSettingView;
import com.ject.notification.application.service.NotificationSettingService;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationSettingController implements NotificationSettingApi {

    private final NotificationSettingService notificationSettingService;
    private final ServiceTime serviceTime;

    public NotificationSettingController(NotificationSettingService notificationSettingService,
                                         ServiceTime serviceTime) {
        this.notificationSettingService = notificationSettingService;
        this.serviceTime = serviceTime;
    }

    @Override
    public ApiResponse<NotificationSettingListResponse> getSettings(Long memberId) {
        return ApiResponse.success(new NotificationSettingListResponse(
                notificationSettingService.getSettings(memberId).stream()
                        .map(this::toResponse)
                        .toList()));
    }

    @Override
    public ApiResponse<NotificationSettingResponse> updateSetting(Long memberId,
                                                                  NotificationSettingUpdateRequest request) {
        return ApiResponse.success(toResponse(notificationSettingService.updateSetting(memberId,
                request.type().name(), request.enabled())));
    }

    private NotificationSettingResponse toResponse(NotificationSettingView view) {
        return new NotificationSettingResponse(NotificationSettingType.valueOf(view.type()), view.enabled(),
                serviceTime.toOffset(view.changedAt()));
    }
}
