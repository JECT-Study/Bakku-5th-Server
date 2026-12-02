package com.ject.exchange.application.dto.command;

import com.ject.common.core.cqrs.command.Command;

/**
 * 게시글 작성자가 선택한 후보로 대상 글과 교환을 함께 완료한다 (G-02-3)
 */
public record CompleteExchangeManuallyCommand(
        Long postId,
        Long exchangeId,
        Long ownerId
) implements Command<Long> {
}
