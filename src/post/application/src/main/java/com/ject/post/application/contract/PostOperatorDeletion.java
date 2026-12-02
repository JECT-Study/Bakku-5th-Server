package com.ject.post.application.contract;

// 운영자가 신고된 글 1건을 지움. 작성자 확인 없음, 교환 가능 · 예약중만 (H-02-1). 못 지우면 PostOperatorDeletionRejectedException
public interface PostOperatorDeletion {

    void deleteByOperator(Long postId);
}
