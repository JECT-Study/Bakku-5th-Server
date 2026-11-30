package com.ject.post.domain.exception;

import com.ject.common.core.exception.DomainException;

public class MemberPostsBlockedException extends DomainException {

    public MemberPostsBlockedException(Long memberId) {
        super(PostErrorCode.MEMBER_POSTS_BLOCKED, "차단 관계인 회원의 게시글은 볼 수 없습니다. memberId=" + memberId);
    }
}
