package com.ject.chat.api.dto.request;

import com.ject.chat.api.dto.enums.MessageType;
import com.ject.chat.api.dto.validation.UuidV7;
import com.ject.chat.api.dto.validation.ValidSendMessage;
import com.ject.chat.application.dto.ChatMessageSendType;
import com.ject.chat.application.dto.ChatPlace;
import com.ject.chat.application.dto.command.SendChatMessageCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "메시지 보내기")
@ValidSendMessage
public record SendMessageRequest(
        @Schema(description = "FE가 만든 UUID v7. 같은 값으로 다시 보내면 새로 저장하지 않고 기존 메시지를 반환", example = "01933f5e-7b2a-7000-8000-000000000001")
        @NotBlank @UuidV7
        String clientMessageId,

        @Schema(description = "TEXT / IMAGE / PLACE (2차). SYSTEM · CARD는 보낼 수 없음", example = "TEXT")
        @NotNull
        MessageType type,

        @Schema(description = "TEXT일 때 필수. 1~1,000자, 공백만은 불가", example = "내일 3시 홍대입구역 어떠세요?")
        @Size(max = 1000)
        String text,

        @Schema(description = "IMAGE일 때 필수. 업로드한 이미지 key, 1~5장", example = "[\"chat/tmp/a.jpg\", \"chat/tmp/b.jpg\"]")
        @Size(min = 1, max = 5)
        List<String> imageKeys,

        @Schema(description = "PLACE일 때 필수. 보낼 장소")
        @Valid
        PlaceRequest place
) {

    public SendChatMessageCommand toCommand(Long chatRoomId, Long senderUserId) {
        return new SendChatMessageCommand(
                chatRoomId,
                senderUserId,
                clientMessageId,
                ChatMessageSendType.valueOf(type.name()),
                text,
                imageKeys,
                toPlace());
    }

    private ChatPlace toPlace() {
        return place == null ? null : new ChatPlace(place.name(), place.address(), place.lat(), place.lng());
    }
}
