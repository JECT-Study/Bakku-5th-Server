package com.ject.chat.application.service;

import com.ject.chat.application.dto.PostChatRequestCount;
import com.ject.chat.application.port.ChatRequestCountReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("253-chat-request-count-batch")
class PostChatRequestCountQueryServiceTest {

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-1")
    @Tag("AC:253-chat-request-count-batch:AC-3")
    @DisplayName("입력 순서대로 활성 요청 수를 반환하고 집계 행이 없는 게시글은 0으로 보완한다")
    void getRequestCounts_returnsCountsAndFillsMissingPostWithZero() {
        FakeChatRequestCountReader reader = new FakeChatRequestCountReader(List.of(
                new ChatRequestCountReader.Row(30L, 2L),
                new ChatRequestCountReader.Row(10L, 1L)
        ));
        PostChatRequestCountQueryService service = new PostChatRequestCountQueryService(reader);

        List<PostChatRequestCount> result = service.getRequestCounts(List.of(10L, 20L, 30L));

        assertEquals(List.of(
                new PostChatRequestCount(10L, 1),
                new PostChatRequestCount(20L, 0),
                new PostChatRequestCount(30L, 2)
        ), result);
        assertEquals(List.of(10L, 20L, 30L), reader.lastPostIds);
        assertEquals(1, reader.callCount);
    }

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-4")
    @DisplayName("중복 게시글 ID는 첫 등장 순서로 한 번만 조회하고 반환한다")
    void getRequestCounts_deduplicatesPostIdsPreservingFirstOccurrenceOrder() {
        FakeChatRequestCountReader reader = new FakeChatRequestCountReader(List.of(
                new ChatRequestCountReader.Row(20L, 3L),
                new ChatRequestCountReader.Row(10L, 1L)
        ));
        PostChatRequestCountQueryService service = new PostChatRequestCountQueryService(reader);

        List<PostChatRequestCount> result = service.getRequestCounts(List.of(20L, 10L, 20L, 10L));

        assertEquals(List.of(
                new PostChatRequestCount(20L, 3),
                new PostChatRequestCount(10L, 1)
        ), result);
        assertEquals(List.of(20L, 10L), reader.lastPostIds);
    }

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-5")
    @DisplayName("빈 입력은 reader를 호출하지 않고 빈 목록을 반환한다")
    void getRequestCounts_emptyInput_doesNotCallReader() {
        FakeChatRequestCountReader reader = new FakeChatRequestCountReader(List.of());
        PostChatRequestCountQueryService service = new PostChatRequestCountQueryService(reader);

        List<PostChatRequestCount> result = service.getRequestCounts(List.of());

        assertEquals(List.of(), result);
        assertEquals(0, reader.callCount);
    }

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-5")
    @DisplayName("null 입력 컬렉션과 null 원소는 명시적으로 거부한다")
    void getRequestCounts_invalidNullInput_throwsIllegalArgumentException() {
        FakeChatRequestCountReader reader = new FakeChatRequestCountReader(List.of());
        PostChatRequestCountQueryService service = new PostChatRequestCountQueryService(reader);
        List<Long> postIdsWithNull = new ArrayList<>();
        postIdsWithNull.add(10L);
        postIdsWithNull.add(null);

        assertThrows(IllegalArgumentException.class, () -> service.getRequestCounts(null));
        assertThrows(IllegalArgumentException.class, () -> service.getRequestCounts(postIdsWithNull));
        assertEquals(0, reader.callCount);
    }

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-5")
    @DisplayName("reader가 같은 게시글의 집계 행을 중복 반환하면 명시적으로 실패한다")
    void getRequestCounts_duplicateReaderRows_throwsIllegalStateException() {
        FakeChatRequestCountReader reader = new FakeChatRequestCountReader(List.of(
                new ChatRequestCountReader.Row(10L, 1L),
                new ChatRequestCountReader.Row(10L, 2L)
        ));
        PostChatRequestCountQueryService service = new PostChatRequestCountQueryService(reader);

        assertThrows(IllegalStateException.class, () -> service.getRequestCounts(List.of(10L)));
    }

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-5")
    @DisplayName("집계 수가 int 범위를 넘으면 절삭하지 않고 실패한다")
    void getRequestCounts_countOverflow_throwsArithmeticException() {
        FakeChatRequestCountReader reader = new FakeChatRequestCountReader(List.of(
                new ChatRequestCountReader.Row(10L, (long) Integer.MAX_VALUE + 1)
        ));
        PostChatRequestCountQueryService service = new PostChatRequestCountQueryService(reader);

        assertThrows(ArithmeticException.class, () -> service.getRequestCounts(List.of(10L)));
    }

    private static class FakeChatRequestCountReader implements ChatRequestCountReader {
        private final List<Row> rows;
        private int callCount;
        private List<Long> lastPostIds = List.of();

        private FakeChatRequestCountReader(List<Row> rows) {
            this.rows = rows;
        }

        @Override
        public List<Row> countActiveRequestsByPostIds(Collection<Long> postIds) {
            callCount++;
            lastPostIds = List.copyOf(postIds);
            return rows;
        }
    }
}
