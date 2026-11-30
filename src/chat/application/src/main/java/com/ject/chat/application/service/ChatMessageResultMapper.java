package com.ject.chat.application.service;

import com.ject.chat.application.dto.CardMessageContentResult;
import com.ject.chat.application.dto.ChatMessageCardType;
import com.ject.chat.application.dto.ChatMessageContentResult;
import com.ject.chat.application.dto.ChatMessageResult;
import com.ject.chat.application.dto.ChatMessageSystemCode;
import com.ject.chat.application.dto.ChatMessageSystemLinkType;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ImageMessageContentResult;
import com.ject.chat.application.dto.PlaceMessageContentResult;
import com.ject.chat.application.dto.SystemMessageContentResult;
import com.ject.chat.application.dto.TextMessageContentResult;
import com.ject.chat.domain.domain.message.CardContent;
import com.ject.chat.domain.domain.message.ChatMessage;
import com.ject.chat.domain.domain.message.ChatMessageContent;
import com.ject.chat.domain.domain.message.ImageContent;
import com.ject.chat.domain.domain.message.PlaceContent;
import com.ject.chat.domain.domain.message.SystemContent;
import com.ject.chat.domain.domain.message.TextContent;

/**
 * ChatMessage 도메인을 CH-3 이력 조회와 CH-4 단건 조회가 함께 쓰는 ChatMessageResult로 바꾼다
 */
final class ChatMessageResultMapper {

    private ChatMessageResultMapper() {
    }

    static ChatMessageResult toResult(ChatMessage message) {
        return new ChatMessageResult(
                message.getId(),
                message.getChatRoomId(),
                message.getSenderUserId(),
                mapEnum(message.getType(), ChatMessageType.class),
                toContentResult(message.getContent()),
                message.getClientMessageId(),
                message.getCreatedAt()
        );
    }

    private static ChatMessageContentResult toContentResult(ChatMessageContent content) {
        return switch (content) {
            case TextContent text -> new TextMessageContentResult(text.text(), text.externalTradeDetected());
            case ImageContent image -> new ImageMessageContentResult(image.imageUrls());
            case PlaceContent place -> new PlaceMessageContentResult(place.name(), place.address(),
                    place.latitude(), place.longitude());
            case SystemContent system -> new SystemMessageContentResult(
                    mapEnum(system.code(), ChatMessageSystemCode.class),
                    system.text(),
                    mapEnum(system.linkType(), ChatMessageSystemLinkType.class),
                    system.linkId());
            case CardContent card -> new CardMessageContentResult(
                    mapEnum(card.cardType(), ChatMessageCardType.class), card.targetId());
        };
    }

    private static <E extends Enum<E>> E mapEnum(Enum<?> source, Class<E> target) {
        return source == null ? null : Enum.valueOf(target, source.name());
    }
}
