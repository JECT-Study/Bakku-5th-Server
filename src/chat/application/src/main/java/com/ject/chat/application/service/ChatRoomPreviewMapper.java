package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMessageCardType;
import com.ject.chat.application.port.ChatRoomListReader;
import org.springframework.stereotype.Component;

/**
 * CH-1 목록의 마지막 메시지 원시 값을 한 줄 미리보기 문구로 바꾼다 (AC-5)
 */
@Component
public class ChatRoomPreviewMapper {

    public String map(ChatRoomListReader.Row row) {
        return switch (row.lastMessageType()) {
            case TEXT -> row.lastMessageText();
            case IMAGE -> "사진";
            case PLACE -> "장소";
            case SYSTEM -> row.lastMessageSystemText();
            case CARD -> cardPreview(row.lastMessageCardType(), row.viewerIsRequester());
        };
    }

    /**
     * EXCHANGE_ITEMS는 조회 회원 역할에 따라 받은·보낸 요청 문구를 가른다. 다른 카드는 종류별 고정 요약이며,
     * 새 카드 종류가 추가되면 이 switch가 컴파일 단계에서 누락을 드러낸다
     */
    private static String cardPreview(ChatMessageCardType cardType, boolean viewerIsRequester) {
        return switch (cardType) {
            case EXCHANGE_ITEMS -> viewerIsRequester ? "교환 요청을 보냈어요" : "교환 요청이 왔어요";
            case APPOINTMENT_PROPOSAL -> "약속을 제안했어요";
            case APPOINTMENT_CONFIRMED -> "약속이 확정됐어요";
            case APPOINTMENT_CHANGE -> "약속 변경을 요청했어요";
            case CANCELLATION_REQUEST -> "취소를 요청했어요";
            case EXCHANGE_CONFIRMATION -> "교환 확인을 요청했어요";
            case EXCHANGE_COMPLETED -> "교환이 완료됐어요";
        };
    }
}
