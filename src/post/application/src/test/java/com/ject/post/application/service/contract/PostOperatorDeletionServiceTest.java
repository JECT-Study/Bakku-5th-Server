package com.ject.post.application.service.contract;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.common.event.post.PostDeleted;
import com.ject.post.application.FakePostRepository;
import com.ject.post.application.contract.PostOperatorDeletionRejectedException;
import com.ject.post.domain.domain.Place;
import com.ject.post.domain.domain.Post;
import com.ject.post.domain.domain.PostCategory;
import com.ject.post.domain.domain.PostStatus;
import com.ject.post.domain.exception.PostConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostOperatorDeletionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");
    private static final Long AUTHOR_ID = 3L;

    private FakePostRepository postRepository;
    private List<Object> events;
    private PostOperatorDeletionService service;

    @BeforeEach
    void setUp() {
        postRepository = new FakePostRepository(NOW);
        events = new ArrayList<>();
        service = new PostOperatorDeletionService(postRepository, events::add,
                new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
    }

    @ParameterizedTest
    @EnumSource(value = PostStatus.class, names = {"AVAILABLE", "RESERVED"})
    @DisplayName("교환 가능 · 예약중 글은 작성자 확인 없이 지우고 PostDeleted를 한 번 발행한다")
    void delete_availableOrReserved(PostStatus status) {
        Long postId = save(status);

        service.deleteByOperator(postId);

        Post deleted = postRepository.findById(postId).orElseThrow();
        assertEquals(PostStatus.DELETED, deleted.getStatus());
        assertEquals(NOW, deleted.getDeletedAt());
        assertEquals(new PostDeleted(postId, AUTHOR_ID, NOW), events.getFirst());
        assertEquals(2, events.size());
    }

    @Test
    @DisplayName("작성자에게 게시글 삭제 운영 안내를 보낸다")
    void delete_notifiesAuthor() {
        // given
        Long postId = save(PostStatus.AVAILABLE);

        // when
        service.deleteByOperator(postId);

        // then
        NotificationRequested notice = (NotificationRequested) events.get(1);
        assertEquals(NotificationType.OPERATION_NOTICE, notice.type());
        assertEquals(List.of(AUTHOR_ID), notice.receiverIds());
        assertNull(notice.senderId());
        assertEquals(new NotificationRequested.Target(NotificationTargetType.MY_POSTS, AUTHOR_ID), notice.target());
        assertEquals(OperationNoticeKind.POST_DELETED.name(),
                notice.params().get(NotificationRequested.OPERATION_NOTICE_KIND));
        assertEquals("post-deleted:" + postId, notice.notificationKey());
        assertNull(notice.scheduledAt());
    }

    @Test
    @DisplayName("교환 완료 글은 INVALID_STATUS로 거부하고 지우지도 발행하지도 않는다")
    void delete_completed_rejects() {
        Long postId = save(PostStatus.COMPLETED);

        PostOperatorDeletionRejectedException e = assertThrows(PostOperatorDeletionRejectedException.class,
                () -> service.deleteByOperator(postId));

        assertEquals(postId, e.getPostId());
        assertEquals(PostOperatorDeletionRejectedException.Reason.INVALID_STATUS, e.getReason());
        assertEquals(PostStatus.COMPLETED, postRepository.findById(postId).orElseThrow().getStatus());
        assertEquals(0, postRepository.deleteCalls);
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("이미 삭제된 글 · 없는 글은 NOT_FOUND")
    void delete_deletedOrMissing_rejects() {
        Long deleted = save(PostStatus.DELETED);

        assertEquals(PostOperatorDeletionRejectedException.Reason.NOT_FOUND, assertThrows(
                PostOperatorDeletionRejectedException.class, () -> service.deleteByOperator(deleted)).getReason());
        assertEquals(PostOperatorDeletionRejectedException.Reason.NOT_FOUND, assertThrows(
                PostOperatorDeletionRejectedException.class, () -> service.deleteByOperator(404L)).getReason());
        assertTrue(events.isEmpty());
    }

    @Test
    @DisplayName("저장 중 동시 변경 충돌이면 CONFLICT, 발행하지 않는다")
    void delete_conflict_rejects() {
        Long postId = save(PostStatus.AVAILABLE);
        postRepository.deleteFailure = PostConflictException.onDelete(postId);

        PostOperatorDeletionRejectedException e = assertThrows(PostOperatorDeletionRejectedException.class,
                () -> service.deleteByOperator(postId));

        assertEquals(PostOperatorDeletionRejectedException.Reason.CONFLICT, e.getReason());
        assertTrue(events.isEmpty());
    }

    private Long save(PostStatus status) {
        return postRepository.save(Post.builder()
                .authorId(AUTHOR_ID)
                .status(status)
                .imageKeys(List.of("post/1/a.jpg"))
                .title("치이카와 하치와레 가챠 키링")
                .category(PostCategory.CHARACTER)
                .opened(false)
                .place(new Place(37.5563, 126.9236, "스타벅스 홍대동교점", "서울특별시 마포구 동교동", null))
                .deletedAt(status == PostStatus.DELETED ? NOW.minusSeconds(60) : null)
                .build()).getId();
    }
}
