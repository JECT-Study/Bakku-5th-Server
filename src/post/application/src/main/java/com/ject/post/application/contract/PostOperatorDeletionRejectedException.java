package com.ject.post.application.contract;

import lombok.Getter;

@Getter
public class PostOperatorDeletionRejectedException extends RuntimeException {

    public enum Reason {
        NOT_FOUND,
        INVALID_STATUS,
        CONFLICT
    }

    private final Long postId;
    private final Reason reason;

    public PostOperatorDeletionRejectedException(Long postId, Reason reason, Throwable cause) {
        super("게시글을 운영 삭제할 수 없습니다. postId=" + postId + " reason=" + reason, cause);
        this.postId = postId;
        this.reason = reason;
    }
}
