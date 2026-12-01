package com.ject.user.application.dto;

import java.time.Instant;

/**
 * 신고 처리 요청.
 *
 * @param action   취한 조치 (NONE · WARNED · RESTRICTED · BANNED · CONTENT_DELETED)
 * @param memberId 조치할 회원. 신고에 신고당한 회원이 없을 때(교환글 · 채팅방 신고) 운영자가 직접 지정한다
 * @param until    기간 이용 제한이 풀리는 시각. action이 RESTRICTED일 때만 쓴다
 * @param memo     운영자 메모
 */
public record ResolveReportCommand(Long reportId, String action, Long memberId, Instant until, String memo) {
}
