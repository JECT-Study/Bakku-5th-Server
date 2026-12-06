package com.ject.exchange.application.service.query;

import com.ject.common.core.cqrs.query.QueryHandler;
import com.ject.exchange.application.dto.dto.ChatRoomInfo;
import com.ject.exchange.application.dto.dto.ExchangeHistoryItemResult;
import com.ject.exchange.application.dto.dto.ExchangeHistoryPageResult;
import com.ject.exchange.application.dto.dto.ExchangeHistoryResult;
import com.ject.exchange.application.dto.dto.PostInfo;
import com.ject.exchange.application.dto.dto.UserInfo;
import com.ject.exchange.application.dto.query.GetExchangeHistoryQuery;
import com.ject.exchange.application.port.ChatRoomPort;
import com.ject.exchange.application.port.PostPort;
import com.ject.exchange.application.port.UserPort;
import com.ject.exchange.domain.domain.exchange.OfferType;
import com.ject.exchange.domain.domain.history.ExchangeHistory;
import com.ject.exchange.domain.domain.history.ExchangeHistoryCursor;
import com.ject.exchange.domain.domain.history.ExchangeHistoryOfferedItem;
import com.ject.exchange.domain.repository.ExchangeHistoryRepository;
import com.ject.exchange.domain.repository.ExchangeHistoryTerminalAppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 로그인 회원의 교환 내역 목록 조회 (G-04-1). exchangeHistoryRepository가 필터 · 정렬 · cursor
 * 후보(결과/자동 완료/resolvedAt 포함)를 한 번에 가져오고, 여기서는 post · user · chat을 각각 한 번씩
 * 일괄 조회해 응답을 조립한다 (AC-8). terminalAppointmentRepository는 이 Handler가 직접 쓰지 않지만
 * infrastructure가 같은 후보 조회에 쓰는 종료 약속 일괄 계약이라 생성 그래프를 여기서 함께 구성한다.
 */
@Service
@RequiredArgsConstructor
public class GetExchangeHistoryHandler implements QueryHandler<GetExchangeHistoryQuery, ExchangeHistoryPageResult> {

    private static final String WITHDRAWN_NICKNAME = "탈퇴한 사용자";

    private final ExchangeHistoryRepository exchangeHistoryRepository;
    private final ExchangeHistoryTerminalAppointmentRepository terminalAppointmentRepository;
    private final PostPort postPort;
    private final UserPort userPort;
    private final ChatRoomPort chatRoomPort;

    @Override
    @Transactional(readOnly = true)
    public ExchangeHistoryPageResult handle(GetExchangeHistoryQuery query) {
        ExchangeHistoryCursor cursor = ExchangeHistoryCursor.decode(query.cursor());
        List<ExchangeHistory> candidates = exchangeHistoryRepository.findPage(
                query.viewerId(), query.filter(), cursor, query.size());
        if (candidates.isEmpty()) {
            return new ExchangeHistoryPageResult(List.of(), null, false);
        }

        boolean hasNext = candidates.size() > query.size();
        List<ExchangeHistory> page = hasNext ? candidates.subList(0, query.size()) : candidates;
        String nextCursor = hasNext
                ? ExchangeHistoryCursor.of(page.get(page.size() - 1).resolvedAt(),
                        page.get(page.size() - 1).exchangeId()).encode()
                : null;

        Map<Long, PostInfo> postsById = postPort.findAllByIds(postIdsOf(page)).stream()
                .collect(Collectors.toMap(PostInfo::id, Function.identity()));
        Map<Long, UserInfo> usersById = userPort.findAllByIds(userIdsOf(page)).stream()
                .collect(Collectors.toMap(UserInfo::id, Function.identity()));
        List<Long> exchangeIds = page.stream().map(ExchangeHistory::exchangeId).distinct().toList();
        Map<Long, ChatRoomInfo> chatLinks = chatRoomPort.findAllLinksByExchangeIds(exchangeIds, query.viewerId());

        List<ExchangeHistoryItemResult> items = page.stream()
                .map(history -> toItemResult(history, postsById, usersById, chatLinks, query.viewerId()))
                .toList();
        return new ExchangeHistoryPageResult(items, nextCursor, hasNext);
    }

    /**
     * 조회가 필요한 글 ID: 대상 게시글과(순서상 먼저) POST 방식 첨부 아이템의 원본 글(순서 보존). 목록 전체를
     * 한 번에 모아 중복 없이 조회한다 (AC-8)
     */
    private static List<Long> postIdsOf(List<ExchangeHistory> page) {
        LinkedHashSet<Long> postIds = new LinkedHashSet<>();
        for (ExchangeHistory history : page) {
            postIds.add(history.postId());
            if (history.offerType() == OfferType.POST) {
                for (ExchangeHistoryOfferedItem item : history.offeredItems()) {
                    if (item.sourcePostId() != null) {
                        postIds.add(item.sourcePostId());
                    }
                }
            }
        }
        return List.copyOf(postIds);
    }

    /**
     * 조회가 필요한 회원 ID: 요청자 · 게시자(상대 닉네임 조립용). 목록 전체를 한 번에 모아 중복 없이 조회한다 (AC-8)
     */
    private static List<Long> userIdsOf(List<ExchangeHistory> page) {
        LinkedHashSet<Long> userIds = new LinkedHashSet<>();
        for (ExchangeHistory history : page) {
            userIds.add(history.requestUserId());
            userIds.add(history.ownerId());
        }
        return List.copyOf(userIds);
    }

    /**
     * 조회자가 교환 시점의 게시자(history.ownerId)이면 대상 게시글이 내 제품이고 첨부 아이템이 상대 제품이다.
     * 아니면 반대다. 역할은 ExchangeHistory에 저장된 참여자 관계로만 가른다. 대상 게시글은 제목을 가져오는
     * 용도일 뿐이라 삭제·수정으로 현재 소유자가 바뀌거나 글이 없어져도 교환 시점의 역할은 바뀌지 않는다 (review-1)
     */
    private ExchangeHistoryItemResult toItemResult(ExchangeHistory history, Map<Long, PostInfo> posts,
                                                    Map<Long, UserInfo> users, Map<Long, ChatRoomInfo> chatLinks,
                                                    Long viewerId) {
        PostInfo targetPost = posts.get(history.postId());
        boolean viewerIsOwner = history.ownerId().equals(viewerId);

        List<String> myItemNames;
        String counterpartItemName;
        if (viewerIsOwner) {
            myItemNames = List.of(titleOf(targetPost));
            counterpartItemName = summarize(offeredItemNamesOf(history, posts));
        } else {
            myItemNames = offeredItemNamesOf(history, posts);
            counterpartItemName = titleOf(targetPost);
        }

        Long counterpartId = history.requestUserId().equals(viewerId) ? history.ownerId() : history.requestUserId();
        UserInfo counterpart = users.get(counterpartId);
        String counterpartNickname = counterpart == null ? WITHDRAWN_NICKNAME : counterpart.nickname();

        ChatRoomInfo chatLink = chatLinks.get(history.exchangeId());
        boolean chatRoomAvailable = chatLink != null && chatLink.status() == ChatRoomInfo.Status.ACTIVE;
        Long chatRoomId = chatRoomAvailable ? chatLink.chatRoomId() : null;

        return new ExchangeHistoryItemResult(history.exchangeId(), chatRoomId, chatRoomAvailable, myItemNames,
                counterpartItemName, counterpartId, counterpartNickname,
                history.completed() ? ExchangeHistoryResult.COMPLETED : ExchangeHistoryResult.NOT_MET_OR_CANCELED,
                history.resolvedAt(), history.autoCompleted());
    }

    /**
     * 첨부 제품명 (순서 보존). POST면 원본 글 제목, NEW면 아이템 이름 그대로다
     */
    private static List<String> offeredItemNamesOf(ExchangeHistory history, Map<Long, PostInfo> posts) {
        return history.offeredItems().stream()
                .map(item -> history.offerType() == OfferType.POST
                        ? titleOf(posts.get(item.sourcePostId()))
                        : item.name())
                .toList();
    }

    /**
     * 삭제됐거나 조회되지 않은 글은 제목을 비운다 (기존 AppointmentResult 방식과 동일)
     */
    private static String titleOf(PostInfo post) {
        return post == null || post.status() == PostInfo.Status.DELETED ? null : post.title();
    }

    /**
     * 여러 제품은 첫 이름 뒤 " 외 n개"로 요약한다
     */
    private static String summarize(List<String> names) {
        if (names.isEmpty()) {
            return null;
        }
        if (names.size() == 1) {
            return names.get(0);
        }
        return names.get(0) + " 외 " + (names.size() - 1) + "개";
    }
}
