package com.ject.post.application.service.contract;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.NotificationTargetType;
import com.ject.common.event.notification.NotificationType;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.common.event.post.PostDeleted;
import com.ject.post.application.contract.PostOperatorDeletion;
import com.ject.post.application.contract.PostOperatorDeletionRejectedException;
import com.ject.post.application.contract.PostOperatorDeletionRejectedException.Reason;
import com.ject.post.domain.domain.Post;
import com.ject.post.domain.domain.PostStatus;
import com.ject.post.domain.exception.PostConflictException;
import com.ject.post.domain.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PostOperatorDeletionService implements PostOperatorDeletion {

    private final PostRepository postRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ServiceTime serviceTime;

    @Override
    @Transactional
    public void deleteByOperator(Long postId) {
        Post post = postRepository.findById(postId)
                .filter(found -> found.getStatus() != PostStatus.DELETED)
                .orElseThrow(() -> new PostOperatorDeletionRejectedException(postId, Reason.NOT_FOUND, null));
        if (!post.deleteByAuthorWithdrawal(serviceTime.now())) {
            throw new PostOperatorDeletionRejectedException(postId, Reason.INVALID_STATUS, null);
        }
        try {
            postRepository.delete(post);
        } catch (PostConflictException e) {
            throw new PostOperatorDeletionRejectedException(postId, Reason.CONFLICT, e);
        }
        eventPublisher.publishEvent(new PostDeleted(post.getId(), post.getAuthorId(), post.getDeletedAt()));
        notifyAuthor(post);
    }

    /**
     * 작성자에게 운영 안내를 보낸다 (X-01-1 "신고가 접수돼 게시글이 삭제됐어요", PM 12/02 요청 3).
     * 글은 지워져 누르면 내 게시글로 가고, 같은 글을 다시 지워도 안내가 두 번 가지 않게 글 기준 키를 쓴다.
     */
    private void notifyAuthor(Post post) {
        eventPublisher.publishEvent(new NotificationRequested(
                NotificationType.OPERATION_NOTICE,
                List.of(post.getAuthorId()),
                null,
                new NotificationRequested.Target(NotificationTargetType.MY_POSTS, post.getAuthorId()),
                Map.of(NotificationRequested.OPERATION_NOTICE_KIND, OperationNoticeKind.POST_DELETED.name()),
                null,
                null,
                "post-deleted:" + post.getId(),
                null));
    }
}
