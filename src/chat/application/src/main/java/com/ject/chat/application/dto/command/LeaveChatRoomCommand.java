package com.ject.chat.application.dto.command;

import com.ject.chat.application.dto.LeaveChatRoomResult;
import com.ject.common.core.cqrs.command.Command;

/**
 * CH-7 채팅방 나가기. 요청 참여자만 퇴장시키고 실제 처리 시점의 약속·교환 상태를 재판정한다
 *
 * @param chatRoomId 나갈 채팅방 ID
 * @param memberId   나가는 회원. 로그인 회원 ID
 */
public record LeaveChatRoomCommand(
        Long chatRoomId,
        Long memberId
) implements Command<LeaveChatRoomResult> {
}
