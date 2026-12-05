package com.ject.post.application.contract;

import com.ject.common.core.exception.DomainException;
import com.ject.post.domain.exception.PostErrorCode;
import lombok.Getter;

@Getter
public class PostOperatorDeletionRejectedException extends DomainException {

    public enum Reason {
        NOT_FOUND,
        INVALID_STATUS,
        CONFLICT
    }

    private final Long postId;
    private final Reason reason;

    public PostOperatorDeletionRejectedException(Long postId, Reason reason, Throwable cause) {
        super(errorCodeOf(reason), "게시글을 운영 삭제할 수 없습니다. postId=" + postId + " reason=" + reason, cause);
        this.postId = postId;
        this.reason = reason;
    }

    /** 운영자가 왜 못 지웠는지 그대로 알 수 있게 게시글 에러 코드를 쓴다 */
    private static PostErrorCode errorCodeOf(Reason reason) {
        return switch (reason) {
            case NOT_FOUND -> PostErrorCode.POST_NOT_FOUND;
            case INVALID_STATUS -> PostErrorCode.INVALID_STATUS;
            case CONFLICT -> PostErrorCode.CONFLICT;
        };
    }
}
