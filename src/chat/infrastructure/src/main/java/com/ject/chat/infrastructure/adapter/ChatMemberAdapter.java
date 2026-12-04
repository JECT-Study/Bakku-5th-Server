package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatMemberRestriction;
import com.ject.chat.application.dto.ChatMemberUsageStatus;
import com.ject.chat.application.dto.ChatNoShowSummary;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.user.application.dto.MemberSummary;
import com.ject.user.application.dto.MemberUsageStatus;
import com.ject.user.application.dto.NoShowSummary;
import com.ject.user.application.query.BlockRelationQuery;
import com.ject.user.application.query.MemberRestrictionQuery;
import com.ject.user.application.query.MemberSummaryQuery;
import com.ject.user.application.query.MemberUsageStatusQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * user BC의 회원 요약 · 차단 · 이용 제한 계약을 chat 상세·목록 조회에 필요한 형태로 조회한다
 */
@Component
@RequiredArgsConstructor
public class ChatMemberAdapter implements ChatMemberPort {

    private final MemberSummaryQuery memberSummaryQuery;
    private final BlockRelationQuery blockRelationQuery;
    private final MemberRestrictionQuery memberRestrictionQuery;
    private final MemberUsageStatusQuery memberUsageStatusQuery;

    @Override
    public ChatMemberInfo getSummary(Long memberId) {
        MemberSummary summary = memberSummaryQuery.getSummaries(List.of(memberId)).stream()
                .findFirst()
                .orElseThrow();
        return toChatMemberInfo(summary);
    }

    @Override
    public List<ChatMemberInfo> getSummaries(Collection<Long> memberIds) {
        if (memberIds.isEmpty()) {
            return List.of();
        }
        return memberSummaryQuery.getSummaries(memberIds).stream().map(ChatMemberAdapter::toChatMemberInfo).toList();
    }

    @Override
    public boolean isBlocked(Long memberId, Long counterpartId) {
        return blockRelationQuery.isBlocked(memberId, counterpartId);
    }

    @Override
    public List<Long> getBlockRelatedMemberIds(Long memberId) {
        return blockRelationQuery.getBlockRelatedMemberIds(memberId);
    }

    @Override
    public ChatMemberRestriction getRestriction(Long memberId) {
        return new ChatMemberRestriction(memberRestrictionQuery.getRestriction(memberId).restricted());
    }

    @Override
    public ChatMemberUsageStatus getUsageStatus(Long memberId) {
        return toChatMemberUsageStatus(memberUsageStatusQuery.getUsageStatus(memberId));
    }

    private static ChatMemberInfo toChatMemberInfo(MemberSummary summary) {
        return new ChatMemberInfo(summary.userId(), summary.nickname(), summary.completedCount(), summary.withdrawn());
    }

    private static ChatMemberUsageStatus toChatMemberUsageStatus(MemberUsageStatus usageStatus) {
        NoShowSummary noShow = usageStatus.noShow();
        return new ChatMemberUsageStatus(
                new ChatNoShowSummary(noShow.confirmedCount(), noShow.pendingCount()),
                usageStatus.warningCount(),
                usageStatus.restrictedUntil()
        );
    }
}
