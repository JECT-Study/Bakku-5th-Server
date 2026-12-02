package com.ject.chat.application.dto.command;

import com.ject.common.core.cqrs.command.Command;

/**
 * CH-6 이 방 알림 끄기 · 켜기. 성공하면 채팅방 ID를 반환한다
 *
 * @param memberId 로그인 회원. 요청 body나 stub 상수로 정하지 않는다
 * @param enabled  false 끄기 / true 켜기
 */
public record UpdateRoomNotificationCommand(
        Long chatRoomId,
        Long memberId,
        boolean enabled
) implements Command<Long> {
}
