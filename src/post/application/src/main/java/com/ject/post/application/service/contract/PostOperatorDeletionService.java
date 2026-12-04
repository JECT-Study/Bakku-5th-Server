package com.ject.post.application.service.contract;

import com.ject.common.core.time.ServiceTime;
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
    }
}
