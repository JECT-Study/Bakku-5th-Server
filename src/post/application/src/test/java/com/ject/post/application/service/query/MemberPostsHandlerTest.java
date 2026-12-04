package com.ject.post.application.service.query;

import com.ject.common.core.time.ServiceTime;
import com.ject.post.application.FakeBlockRelationPort;
import com.ject.post.application.FakePostChatPort;
import com.ject.post.application.FakePostSummaryReader;
import com.ject.post.application.dto.MyPostCountsResult;
import com.ject.post.application.dto.MyPostPageResult;
import com.ject.post.application.dto.MyPostSummaryResult;
import com.ject.post.application.dto.PostPageResult;
import com.ject.post.application.dto.PostSummaryResult;
import com.ject.post.application.dto.query.GetMemberPostsQuery;
import com.ject.post.application.dto.query.GetMyPostCountsQuery;
import com.ject.post.application.dto.query.GetMyPostsQuery;
import com.ject.post.application.port.PostSummaryReader;
import com.ject.post.domain.domain.PostStatus;
import com.ject.post.domain.exception.MemberPostsBlockedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemberPostsHandlerTest {

    private static final Instant NOW = Instant.parse("2026-11-30T05:00:00Z");
    private static final ServiceTime SERVICE_TIME = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
    private static final Long ME = 3L;
    private static final Long OTHER = 7L;

    @Test
    @DisplayName("내 게시글: 토큰 회원 · 고른 상태로 size + 1개를 요청하고, 더 있으면 마지막 ID를 다음 커서로")
    void myPosts_pageAndStatus() {
        // given
        FakePostSummaryReader reader = new FakePostSummaryReader(rows(ME, PostStatus.RESERVED, 30, 29, 28));

        // when
        MyPostPageResult result = new GetMyPostsHandler(reader, new FakePostChatPort(), SERVICE_TIME)
                .handle(new GetMyPostsQuery(ME, "RESERVED", 31L, 2));

        // then
        assertEquals(ME, reader.receivedAuthorId);
        assertEquals(PostStatus.RESERVED, reader.receivedStatus);
        assertEquals(31L, reader.receivedCursorId);
        assertEquals(3, reader.receivedLimit);
        assertEquals(List.of(30L, 29L), result.content().stream().map(card -> card.post().id()).toList());
        assertTrue(result.content().get(0).post().isMine());
        assertTrue(result.hasNext());
        assertEquals(29L, result.nextCursorId());
    }

    @Test
    @DisplayName("내 게시글: 보여줄 글들의 요청 수를 한 번에 조회해 카드마다 넣는다 (다음 페이지 확인용 글은 빼고)")
    void myPosts_chatCounts() {
        // given
        FakePostSummaryReader reader = new FakePostSummaryReader(rows(ME, PostStatus.AVAILABLE, 30, 29, 28));
        FakePostChatPort chatPort = new FakePostChatPort().givenRequestCount(30L, 3);

        // when
        MyPostPageResult result = new GetMyPostsHandler(reader, chatPort, SERVICE_TIME)
                .handle(new GetMyPostsQuery(ME, "AVAILABLE", null, 2));

        // then
        assertEquals(List.of(3, 0), result.content().stream().map(MyPostSummaryResult::chatCount).toList());
        assertEquals(List.of(List.of(30L, 29L)), chatPort.requestCountCalls);
    }

    @Test
    @DisplayName("내 게시글 개수: 토큰 회원의 상태별 개수를 그대로 준다")
    void myPostCounts() {
        // given
        FakePostSummaryReader reader = new FakePostSummaryReader(List.of());
        reader.counts = new PostSummaryReader.Counts(3, 1, 5);

        // when
        MyPostCountsResult result = new GetMyPostCountsHandler(reader).handle(new GetMyPostCountsQuery(ME));

        // then
        assertEquals(ME, reader.receivedAuthorId);
        assertEquals(new MyPostCountsResult(3, 1, 5), result);
    }

    @Test
    @DisplayName("게시자 게시글: 그 회원의 교환 가능 글만 요청하고, 마지막 페이지면 다음 커서 없음")
    void memberPosts_availableOnly() {
        // given
        FakePostSummaryReader reader = new FakePostSummaryReader(rows(OTHER, PostStatus.AVAILABLE, 30));

        // when
        PostPageResult result = memberHandler(reader, new FakeBlockRelationPort())
                .handle(new GetMemberPostsQuery(ME, OTHER, null, 20));

        // then
        assertEquals(OTHER, reader.receivedAuthorId);
        assertEquals(PostStatus.AVAILABLE, reader.receivedStatus);
        assertEquals(List.of(30L), result.content().stream().map(PostSummaryResult::id).toList());
        assertFalse(result.content().get(0).isMine());
        assertFalse(result.hasNext());
        assertNull(result.nextCursorId());
    }

    @Test
    @DisplayName("게시자 게시글: 내가 차단했든 나를 차단했든 POST_011, 조회하지 않는다")
    void memberPosts_blocked_throws() {
        // given
        FakePostSummaryReader reader = new FakePostSummaryReader(rows(OTHER, PostStatus.AVAILABLE, 30));
        FakeBlockRelationPort blockRelationPort = new FakeBlockRelationPort().block(ME, OTHER).block(9L, ME);

        // when · then
        GetMemberPostsHandler handler = memberHandler(reader, blockRelationPort);
        assertThrows(MemberPostsBlockedException.class,
                () -> handler.handle(new GetMemberPostsQuery(ME, OTHER, null, 20)));
        assertThrows(MemberPostsBlockedException.class,
                () -> handler.handle(new GetMemberPostsQuery(ME, 9L, null, 20)));
        assertNull(reader.receivedAuthorId);
    }

    @Test
    @DisplayName("게시자 게시글: 내 프로필이면 차단 확인 없이 내 교환 가능 글을 준다")
    void memberPosts_myProfile() {
        // given
        FakePostSummaryReader reader = new FakePostSummaryReader(rows(ME, PostStatus.AVAILABLE, 30));

        // when
        PostPageResult result = memberHandler(reader, new FakeBlockRelationPort())
                .handle(new GetMemberPostsQuery(ME, ME, null, 20));

        // then
        assertEquals(PostStatus.AVAILABLE, reader.receivedStatus);
        assertTrue(result.content().get(0).isMine());
    }

    private static GetMemberPostsHandler memberHandler(FakePostSummaryReader reader,
                                                       FakeBlockRelationPort blockRelationPort) {
        return new GetMemberPostsHandler(reader, blockRelationPort, SERVICE_TIME);
    }

    private static List<PostSummaryReader.Row> rows(Long authorId, PostStatus status, long... ids) {
        return LongStream.of(ids)
                .mapToObj(id -> new PostSummaryReader.Row(id, authorId, "post/" + id + "/a.jpg", "치이카와 키링",
                        "서울특별시 마포구 동교동", status, null, null, NOW))
                .toList();
    }
}
