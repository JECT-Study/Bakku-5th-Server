package com.ject.user.api.controller;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.web.response.ApiResponse;
import com.ject.user.api.controller.api.MemberApi;
import com.ject.user.api.dto.enums.Gender;
import com.ject.user.api.dto.enums.MannerTier;
import com.ject.user.api.dto.enums.NicknameUnavailableReason;
import com.ject.user.api.dto.enums.NoShowStatus;
import com.ject.user.api.dto.enums.SocialProvider;
import com.ject.user.api.dto.request.MarketingConsentRequest;
import com.ject.user.api.dto.request.NicknameUpdateRequest;
import com.ject.user.api.dto.request.WithdrawalRequest;
import com.ject.user.api.dto.response.CursorPageResponse;
import com.ject.user.api.dto.response.MarketingConsentResponse;
import com.ject.user.api.dto.response.MemberProfileResponse;
import com.ject.user.api.dto.response.MyInfoResponse;
import com.ject.user.api.dto.response.NicknameAvailabilityResponse;
import com.ject.user.api.dto.response.NicknameUpdateResponse;
import com.ject.user.api.dto.response.NoShowResponse;
import com.ject.user.api.dto.response.NoShowSummaryResponse;
import com.ject.user.api.dto.response.WithdrawalNoticeResponse;
import com.ject.user.application.dto.MarketingConsent;
import com.ject.user.application.dto.MemberProfile;
import com.ject.user.application.dto.MyInfo;
import com.ject.user.application.dto.MyNoShows;
import com.ject.user.application.dto.NicknameChange;
import com.ject.user.application.dto.NicknameAvailability;
import com.ject.user.application.dto.NoShowSummary;
import com.ject.user.application.service.MemberProfileService;
import com.ject.user.application.service.MemberService;
import com.ject.user.application.service.NicknameService;
import com.ject.user.application.service.NoShowQueryService;
import com.ject.user.application.service.WithdrawalNoticeService;
import com.ject.user.application.service.WithdrawalService;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class MemberController implements MemberApi {

    private final NicknameService nicknameService;
    private final MemberService memberService;
    private final MemberProfileService memberProfileService;
    private final WithdrawalService withdrawalService;
    private final WithdrawalNoticeService withdrawalNoticeService;
    private final NoShowQueryService noShowQueryService;
    private final ServiceTime serviceTime;

    public MemberController(NicknameService nicknameService, MemberService memberService,
                            MemberProfileService memberProfileService,
                            WithdrawalService withdrawalService, WithdrawalNoticeService withdrawalNoticeService,
                            NoShowQueryService noShowQueryService, ServiceTime serviceTime) {
        this.nicknameService = nicknameService;
        this.memberService = memberService;
        this.memberProfileService = memberProfileService;
        this.withdrawalService = withdrawalService;
        this.withdrawalNoticeService = withdrawalNoticeService;
        this.noShowQueryService = noShowQueryService;
        this.serviceTime = serviceTime;
    }

    @Override
    public ApiResponse<NicknameAvailabilityResponse> checkNickname(String nickname) {
        NicknameAvailability result = nicknameService.checkAvailability(nickname);
        NicknameUnavailableReason reason = result.unavailableReason() == null
                ? null
                : NicknameUnavailableReason.valueOf(result.unavailableReason());
        // 금지어 경고는 출시 후 (A-05-2 · P-02-06)
        return ApiResponse.success(new NicknameAvailabilityResponse(result.available(), reason, false));
    }

    @Override
    public ApiResponse<MyInfoResponse> getMe(Long memberId) {
        MyInfo info = memberService.getMyInfo(memberId);
        Gender gender = info.gender() == null ? null : Gender.valueOf(info.gender());
        MannerTier mannerTier = info.mannerTier() == null ? null : MannerTier.valueOf(info.mannerTier());
        NoShowSummary noShow = noShowQueryService.getSummary(memberId);
        // 받은 후기는 출시 후라 null이다
        return ApiResponse.success(new MyInfoResponse(info.userId(), info.nickname(),
                SocialProvider.valueOf(info.provider()), info.birthDate(), gender,
                info.completedCount(), serviceTime.toOffset(info.nicknameChangeableAt()), info.marketingAgreed(),
                serviceTime.toOffset(info.createdAt()), info.mannerScore(), mannerTier, null,
                new NoShowSummaryResponse(noShow.confirmedCount(), noShow.pendingCount()),
                info.warningCount(), serviceTime.toOffset(info.restrictedUntil())));
    }

    @Override
    public ApiResponse<WithdrawalNoticeResponse> getWithdrawalNotice(Long memberId) {
        int count = withdrawalNoticeService.countInProgressExchanges(memberId);
        return ApiResponse.success(new WithdrawalNoticeResponse(count));
    }

    @Override
    public ApiResponse<Void> withdraw(Long memberId, WithdrawalRequest request) {
        String reason = request == null || request.reason() == null ? null : request.reason().name();
        withdrawalService.withdraw(memberId, reason);
        return ApiResponse.success(null);
    }

    @Override
    public ApiResponse<MarketingConsentResponse> updateMarketingConsent(Long memberId,
                                                                        MarketingConsentRequest request) {
        MarketingConsent consent = memberService.updateMarketingConsent(memberId, request.agreed());
        return ApiResponse.success(new MarketingConsentResponse(consent.agreed(),
                serviceTime.toOffset(consent.changedAt())));
    }

    @Override
    public ApiResponse<NicknameUpdateResponse> updateNickname(Long memberId, NicknameUpdateRequest request) {
        NicknameChange change = memberService.changeNickname(memberId, request.nickname());
        return ApiResponse.success(new NicknameUpdateResponse(change.nickname(),
                serviceTime.toOffset(change.nicknameChangeableAt())));
    }

    @Override
    public ApiResponse<MemberProfileResponse> getProfile(Long memberId, Long userId) {
        MemberProfile profile = memberProfileService.getProfile(memberId, userId);
        MannerTier tier = profile.mannerTier() == null ? null : MannerTier.valueOf(profile.mannerTier());
        return ApiResponse.success(new MemberProfileResponse(profile.userId(), profile.nickname(),
                profile.completedCount(), profile.isMe(), tier));
    }

    @Override
    public ApiResponse<CursorPageResponse<NoShowResponse>> getNoShows(Long memberId, String cursor, Integer size) {
        MyNoShows noShows = noShowQueryService.getMyNoShows(memberId, NoShowCursor.decode(cursor), size);
        List<NoShowResponse> content = noShows.items().stream()
                .map(item -> new NoShowResponse(item.noShowId(), serviceTime.toOffset(item.scheduledAt()),
                        item.placeName(), item.counterpartNickname(), NoShowStatus.valueOf(item.status())))
                .toList();
        return ApiResponse.success(new CursorPageResponse<>(content,
                NoShowCursor.encode(noShows.nextAppointmentId()), noShows.hasNext()));
    }
}
