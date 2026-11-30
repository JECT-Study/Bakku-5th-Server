package com.ject.chat.api.websocket;

import com.ject.common.core.time.ServiceTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 채팅방 이벤트·명령 오류의 UUID v7 ID와 Asia/Seoul 시각 생성을 전담한다 (#198). 이 저장소에는 UUID v7
 * 생성 라이브러리가 없어 RFC 9562 레이아웃(48bit timestamp + version 4bit + 62bit random)을 직접 만든다
 */
@Component
@RequiredArgsConstructor
public class ChatEventMetadataFactory {

    private static final int VERSION_7 = 0x70;
    private static final int VERSION_NIBBLE_MASK = 0x0F;
    private static final int VARIANT_10 = 0x80;
    private static final int VARIANT_BITS_MASK = 0x3F;
    private static final int TIMESTAMP_BYTE_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ServiceTime serviceTime;

    /**
     * 이벤트·오류 ID로 쓸 새 UUID v7 문자열
     */
    public String newUuidV7() {
        return randomUuidV7().toString();
    }

    /**
     * 이벤트·오류 payload의 발생 시각 (Asia/Seoul offset)
     */
    public OffsetDateTime occurredAt() {
        return serviceTime.toOffset(serviceTime.now());
    }

    private UUID randomUuidV7() {
        byte[] value = new byte[16];
        RANDOM.nextBytes(value);

        long timestampMillis = serviceTime.now().toEpochMilli();
        for (int i = 0; i < TIMESTAMP_BYTE_LENGTH; i++) {
            value[i] = (byte) (timestampMillis >> (8 * (TIMESTAMP_BYTE_LENGTH - 1 - i)));
        }
        value[6] = (byte) ((value[6] & VERSION_NIBBLE_MASK) | VERSION_7);
        value[8] = (byte) ((value[8] & VARIANT_BITS_MASK) | VARIANT_10);

        long mostSigBits = 0;
        for (int i = 0; i < 8; i++) {
            mostSigBits = (mostSigBits << 8) | (value[i] & 0xFF);
        }
        long leastSigBits = 0;
        for (int i = 8; i < 16; i++) {
            leastSigBits = (leastSigBits << 8) | (value[i] & 0xFF);
        }
        return new UUID(mostSigBits, leastSigBits);
    }
}
