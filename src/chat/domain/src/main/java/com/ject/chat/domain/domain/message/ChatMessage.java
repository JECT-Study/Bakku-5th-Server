package com.ject.chat.domain.domain.message;

import lombok.Getter;

import java.time.Instant;

@Getter
public class ChatMessage {

    private final Long id;
    private final Long chatRoomId;
    private final Long senderUserId;
    private final ChatMessageType type;
    private final ChatMessageContent content;
    private final String clientMessageId;
    private final String requestFingerprint;
    private final String serverEventKey;
    private final Instant createdAt;
    private final Instant updatedAt;

    private ChatMessage(Long id, Long chatRoomId, Long senderUserId, ChatMessageType type, ChatMessageContent content,
                         String clientMessageId, String requestFingerprint, String serverEventKey, Instant createdAt,
                         Instant updatedAt) {
        this.id = id;
        this.chatRoomId = chatRoomId;
        this.senderUserId = senderUserId;
        this.type = type;
        this.content = content;
        this.clientMessageId = clientMessageId;
        this.requestFingerprint = requestFingerprint;
        this.serverEventKey = serverEventKey;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * 참여자가 보낸 TEXT 메시지를 만든다. fingerprint는 원문으로 계산한다
     */
    public static ChatMessage createText(Long chatRoomId, Long senderUserId, String clientMessageId,
                                          TextContent content) {
        validateUserMessage(chatRoomId, senderUserId, content);
        String fingerprint = ChatMessageRequestFingerprint.compute(chatRoomId, ChatMessageType.TEXT.name(),
                content.text());
        return new ChatMessage(null, chatRoomId, senderUserId, ChatMessageType.TEXT, content, clientMessageId,
                fingerprint, null, null, null);
    }

    /**
     * 참여자가 보낸 IMAGE 메시지를 만든다. fingerprint는 확정된 content의 key로 계산한다
     */
    public static ChatMessage createImage(Long chatRoomId, Long senderUserId, String clientMessageId,
                                           ImageContent content) {
        String fingerprint = ChatMessageRequestFingerprint.compute(chatRoomId, ChatMessageType.IMAGE.name(),
                ChatMessageRequestFingerprint.canonicalizeKeys(content.imageUrls()));
        return createImage(chatRoomId, senderUserId, clientMessageId, content, fingerprint);
    }

    /**
     * 참여자가 보낸 IMAGE 메시지를 만든다. Handler가 key 확정 전 요청 임시 key로 계산한 fingerprint를 그대로
     * 붙여, 정식 key로 바뀐 뒤에도 같은 재요청을 비교할 수 있게 한다
     */
    public static ChatMessage createImage(Long chatRoomId, Long senderUserId, String clientMessageId,
                                           ImageContent content, String requestFingerprint) {
        validateUserMessage(chatRoomId, senderUserId, content);
        return new ChatMessage(null, chatRoomId, senderUserId, ChatMessageType.IMAGE, content, clientMessageId,
                requestFingerprint, null, null, null);
    }

    /**
     * 참여자가 보낸 PLACE 메시지를 만든다. fingerprint는 장소 필드의 정규 표현으로 계산한다
     */
    public static ChatMessage createPlace(Long chatRoomId, Long senderUserId, String clientMessageId,
                                           PlaceContent content) {
        validateUserMessage(chatRoomId, senderUserId, content);
        String fingerprint = ChatMessageRequestFingerprint.compute(chatRoomId, ChatMessageType.PLACE.name(),
                ChatMessageRequestFingerprint.canonicalizePlace(content.name(), content.address(),
                        content.latitude(), content.longitude()));
        return new ChatMessage(null, chatRoomId, senderUserId, ChatMessageType.PLACE, content, clientMessageId,
                fingerprint, null, null, null);
    }

    /**
     * 서버가 만드는 SYSTEM 메시지를 만든다. sender와 clientMessageId는 가지지 않는다. 재처리 멱등 판정이
     * 필요 없는(=호출자가 자연키 등 다른 방법으로 이미 멱등을 보장한) 경우에만 쓴다
     */
    public static ChatMessage createSystem(Long chatRoomId, SystemContent content) {
        validateServerMessage(chatRoomId, content);
        return new ChatMessage(null, chatRoomId, null, ChatMessageType.SYSTEM, content, null, null, null, null,
                null);
    }

    /**
     * 서버가 만드는 SYSTEM 메시지를 만든다. serverEventKey로 같은 source event 재처리를 DB 유일성 제약으로
     * 막는다 (#204)
     */
    public static ChatMessage createSystem(Long chatRoomId, SystemContent content, String serverEventKey) {
        validateServerMessage(chatRoomId, content);
        validateServerEventKeyRequired(serverEventKey);
        return new ChatMessage(null, chatRoomId, null, ChatMessageType.SYSTEM, content, null, null, serverEventKey,
                null, null);
    }

    /**
     * 서버가 만드는 CARD 메시지를 만든다. sender와 clientMessageId는 가지지 않는다. 재처리 멱등 판정이
     * 필요 없는(=호출자가 자연키 등 다른 방법으로 이미 멱등을 보장한) 경우에만 쓴다
     */
    public static ChatMessage createCard(Long chatRoomId, CardContent content) {
        validateServerMessage(chatRoomId, content);
        return new ChatMessage(null, chatRoomId, null, ChatMessageType.CARD, content, null, null, null, null, null);
    }

    /**
     * 서버가 만드는 CARD 메시지를 만든다. serverEventKey로 같은 source event 재처리를 DB 유일성 제약으로
     * 막는다 (#204)
     */
    public static ChatMessage createCard(Long chatRoomId, CardContent content, String serverEventKey) {
        validateServerMessage(chatRoomId, content);
        validateServerEventKeyRequired(serverEventKey);
        return new ChatMessage(null, chatRoomId, null, ChatMessageType.CARD, content, null, null, serverEventKey,
                null, null);
    }

    /**
     * 기존 CARD 메시지에 terminal 상태 변화(제안 철회·거절·자동 거절·확정)를 반영한다. content·id·chatRoomId·
     * createdAt은 그대로 두고 serverEventKey와 updatedAt만 새로 반영해 다음 발행이 MESSAGE_UPDATED가 되게
     * 한다 (#204, AC-3)
     */
    public ChatMessage updateCardTransition(String serverEventKey, Instant updatedAt) {
        if (type != ChatMessageType.CARD) {
            throw new IllegalStateException("CARD 메시지만 상태 변화를 반영할 수 있습니다.");
        }
        validateServerEventKeyRequired(serverEventKey);
        if (updatedAt == null) {
            throw new IllegalArgumentException("갱신 시각이 필요합니다.");
        }
        return new ChatMessage(id, chatRoomId, senderUserId, type, content, clientMessageId, requestFingerprint,
                serverEventKey, createdAt, updatedAt);
    }

    /**
     * 영속 데이터에서 복원한다. 타입별 내용을 재검증해 조회 중 손상을 성공으로 숨기지 않는다. fingerprint·
     * serverEventKey는 없다고 전제한다 (과거 행 호환)
     */
    public static ChatMessage of(Long id, Long chatRoomId, Long senderUserId, ChatMessageType type,
                                  ChatMessageContent content, String clientMessageId, Instant createdAt,
                                  Instant updatedAt) {
        return of(id, chatRoomId, senderUserId, type, content, clientMessageId, null, null, createdAt, updatedAt);
    }

    /**
     * 영속 데이터에서 request fingerprint까지 복원한다. SYSTEM · CARD와 과거 TEXT · IMAGE 행은 null일 수
     * 있다. serverEventKey는 없다고 전제한다 (과거 행 호환)
     */
    public static ChatMessage of(Long id, Long chatRoomId, Long senderUserId, ChatMessageType type,
                                  ChatMessageContent content, String clientMessageId, String requestFingerprint,
                                  Instant createdAt, Instant updatedAt) {
        return of(id, chatRoomId, senderUserId, type, content, clientMessageId, requestFingerprint, null, createdAt,
                updatedAt);
    }

    /**
     * 영속 데이터에서 serverEventKey까지 복원한다 (#204)
     */
    public static ChatMessage of(Long id, Long chatRoomId, Long senderUserId, ChatMessageType type,
                                  ChatMessageContent content, String clientMessageId, String requestFingerprint,
                                  String serverEventKey, Instant createdAt, Instant updatedAt) {
        validateTypeContentMatch(type, content);
        validateServerEventKeyNotUser(type, serverEventKey);
        if (type == ChatMessageType.SYSTEM || type == ChatMessageType.CARD) {
            validateServerMessage(chatRoomId, content);
            validateNoUserIdentity(senderUserId, clientMessageId);
        } else {
            validateUserMessage(chatRoomId, senderUserId, content);
        }
        return new ChatMessage(id, chatRoomId, senderUserId, type, content, clientMessageId, requestFingerprint,
                serverEventKey, createdAt, updatedAt);
    }

    private static void validateUserMessage(Long chatRoomId, Long senderUserId, ChatMessageContent content) {
        if (chatRoomId == null || senderUserId == null || content == null) {
            throw new IllegalArgumentException("사용자 메시지는 채팅방 ID, 보낸 사람, 내용이 모두 필요합니다.");
        }
    }

    private static void validateServerMessage(Long chatRoomId, ChatMessageContent content) {
        if (chatRoomId == null || content == null) {
            throw new IllegalArgumentException("서버 메시지는 채팅방 ID와 내용이 필요합니다.");
        }
    }

    private static void validateNoUserIdentity(Long senderUserId, String clientMessageId) {
        if (senderUserId != null || clientMessageId != null) {
            throw new IllegalArgumentException("SYSTEM·CARD 메시지는 보낸 사람과 clientMessageId를 가질 수 없습니다.");
        }
    }

    private static void validateServerEventKeyNotUser(ChatMessageType type, String serverEventKey) {
        if (type != ChatMessageType.SYSTEM && type != ChatMessageType.CARD && serverEventKey != null) {
            throw new IllegalArgumentException("사용자 메시지는 server event key를 가질 수 없습니다.");
        }
    }

    private static void validateServerEventKeyRequired(String serverEventKey) {
        if (serverEventKey == null || serverEventKey.isBlank()) {
            throw new IllegalArgumentException("server event key가 필요합니다.");
        }
    }

    private static void validateTypeContentMatch(ChatMessageType type, ChatMessageContent content) {
        if (type == null) {
            throw new IllegalArgumentException("메시지 타입이 필요합니다.");
        }
        boolean matches = switch (type) {
            case TEXT -> content instanceof TextContent;
            case IMAGE -> content instanceof ImageContent;
            case PLACE -> content instanceof PlaceContent;
            case SYSTEM -> content instanceof SystemContent;
            case CARD -> content instanceof CardContent;
        };
        if (!matches) {
            throw new IllegalArgumentException("메시지 타입과 내용이 일치하지 않습니다.");
        }
    }
}
