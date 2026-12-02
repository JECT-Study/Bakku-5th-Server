package com.ject.exchange.application.service.query;

import com.ject.common.core.cqrs.query.QueryHandler;
import com.ject.exchange.application.dto.dto.ItemAvailability;
import com.ject.exchange.application.dto.dto.ManualCompletionCandidateResult;
import com.ject.exchange.application.dto.dto.OfferedItemResult;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.dto.dto.PostSummary;
import com.ject.exchange.application.dto.dto.UserInfo;
import com.ject.exchange.application.dto.query.GetManualCompletionCandidatesQuery;
import com.ject.exchange.application.port.ChatRoomPort;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.application.port.UserPort;
import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.domain.exchange.OfferedItem;
import com.ject.exchange.domain.exception.ExchangeErrorCode;
import com.ject.exchange.domain.exception.ExchangeException;
import com.ject.exchange.domain.repository.ExchangeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 게시글 작성자가 조회하는 수동 완료 후보 목록. 대상 글의 ACTIVE 교환 중 요청자가 연결 채팅방에 현재 남아 있는
 * 교환만 후보로 추린다 (G-02-3, AC-1 · AC-2 · AC-3)
 */
@Service
@RequiredArgsConstructor
public class GetManualCompletionCandidatesHandler
        implements QueryHandler<GetManualCompletionCandidatesQuery, List<ManualCompletionCandidateResult>> {

    private final ExchangeRepository exchangeRepository;
    private final PostPort postPort;
    private final UserPort userPort;
    private final ChatRoomPort chatRoomPort;

    @Override
    @Transactional(readOnly = true)
    public List<ManualCompletionCandidateResult> handle(GetManualCompletionCandidatesQuery query) {
        PostInfo targetPost = postPort.findById(query.postId())
                .orElseThrow(() -> new ExchangeException(ExchangeErrorCode.POST_NOT_FOUND));
        if (!targetPost.ownerId().equals(query.viewerId())) {
            throw new ExchangeException(ExchangeErrorCode.NOT_POST_OWNER);
        }
        if (targetPost.status() != PostInfo.Status.AVAILABLE) {
            throw new ExchangeException(ExchangeErrorCode.POST_NOT_REQUESTABLE);
        }

        List<Exchange> candidates = exchangeRepository.findActiveByPostIdOrderByCreatedAt(query.postId()).stream()
                .filter(this::isRequesterPresent)
                .toList();
        if (candidates.isEmpty()) {
            return List.of();
        }

        Map<Long, PostInfo> offeredPosts = postPort.findAllByIds(offeredSourcePostIdsOf(candidates)).stream()
                .collect(Collectors.toMap(PostInfo::id, post -> post));
        Map<Long, UserInfo> requesters = userPort.findAllByIds(requesterIdsOf(candidates)).stream()
                .collect(Collectors.toMap(UserInfo::id, user -> user));

        return candidates.stream()
                .map(exchange -> toCandidateResult(exchange, offeredPosts, requesters))
                .toList();
    }

    /**
     * 요청자가 이 교환의 채팅방에 현재 남아 있는지. 방이 아직 없거나 요청자가 나갔으면 후보에서 뺀다 (AC-1)
     */
    private boolean isRequesterPresent(Exchange exchange) {
        return chatRoomPort.findNotificationSettingByExchangeId(exchange.getId())
                .map(setting -> setting.participants().stream()
                        .anyMatch(participant -> participant.memberId().equals(exchange.getRequestUserId())))
                .orElse(false);
    }

    private static List<Long> offeredSourcePostIdsOf(List<Exchange> candidates) {
        return candidates.stream()
                .flatMap(exchange -> exchange.getOfferedItems().stream())
                .map(OfferedItem::getSourcePostId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private static List<Long> requesterIdsOf(List<Exchange> candidates) {
        return candidates.stream()
                .map(Exchange::getRequestUserId)
                .distinct()
                .toList();
    }

    private static ManualCompletionCandidateResult toCandidateResult(Exchange exchange, Map<Long, PostInfo> posts,
                                                                      Map<Long, UserInfo> requesters) {
        UserInfo requester = requesters.get(exchange.getRequestUserId());
        List<OfferedItemResult> offeredItems = exchange.getOfferedItems().stream()
                .map(item -> toOfferedItemResult(exchange, item, posts))
                .toList();
        return new ManualCompletionCandidateResult(exchange.getId(), exchange.getRequestUserId(),
                requester == null ? null : requester.nickname(), offeredItems);
    }

    /**
     * 요청 당시 첨부 제품 정보. 기존 글 첨부는 글 ID·제목·대표 이미지·현재 상태, 새 제품은 이름·개봉 여부·설명·이미지
     * key를 담는다 (AC-2). 조회자(작성자)가 수정할 수 없으므로 editable은 항상 false다
     */
    private static OfferedItemResult toOfferedItemResult(Exchange exchange, OfferedItem item,
                                                          Map<Long, PostInfo> posts) {
        PostSummary postSummary = null;
        ItemAvailability availability = ItemAvailability.AVAILABLE;
        if (exchange.getOfferType() == OfferType.POST) {
            PostInfo postInfo = posts.get(item.getSourcePostId());
            postSummary = toPostSummary(item.getSourcePostId(), postInfo);
            availability = switch (postSummary.status()) {
                case AVAILABLE -> ItemAvailability.AVAILABLE;
                // 약속 없이 완료하는 흐름이라 "여기서" 예약된 상태는 없다 (G-02-3)
                case RESERVED -> ItemAvailability.RESERVED_ELSEWHERE;
                case COMPLETED -> ItemAvailability.COMPLETED;
                case DELETED -> ItemAvailability.DELETED;
            };
        }
        return new OfferedItemResult(
                item.getId(),
                exchange.getOfferType(),
                availability,
                false,
                postSummary,
                item.getName() == null ? null : item.getName().value(),
                item.getOpened(),
                item.getDescription() == null ? null : item.getDescription().value(),
                exchange.getOfferType() == OfferType.NEW ? item.getImageKeys() : null
        );
    }

    private static PostSummary toPostSummary(Long postId, PostInfo post) {
        if (post == null || post.status() == PostInfo.Status.DELETED) {
            return new PostSummary(postId, null, null, PostInfo.Status.DELETED);
        }
        return new PostSummary(post.id(), post.title(), post.thumbnailKey(), post.status());
    }
}
