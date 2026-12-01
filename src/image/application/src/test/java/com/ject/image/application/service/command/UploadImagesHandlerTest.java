package com.ject.image.application.service.command;

import com.ject.image.application.dto.ImageUpload;
import com.ject.image.application.dto.command.UploadImagesCommand;
import com.ject.image.application.fake.ImageBytes;
import com.ject.image.application.fake.InMemoryImageStorage;
import com.ject.image.application.service.ImageFileValidator;
import com.ject.image.domain.exception.ImageTooLargeException;
import com.ject.image.domain.exception.UnsupportedImageTypeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UploadImagesHandlerTest {

    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    private final InMemoryImageStorage storage = new InMemoryImageStorage();
    private final UploadImagesHandler handler = new UploadImagesHandler(new ImageFileValidator(), storage);

    @Test
    @DisplayName("보낸 순서대로 tmp key를 만들고 판별한 형식으로 저장한다")
    void handle_storesInOrder() {
        List<String> keys = handler.handle(new UploadImagesCommand(3L, "POST",
                List.of(upload(ImageBytes.JPEG), upload(ImageBytes.PNG))));

        assertEquals(2, keys.size());
        assertTrue(keys.get(0).matches("post/tmp/3/" + UUID_PATTERN + "\\.jpg"), keys.get(0));
        assertTrue(keys.get(1).matches("post/tmp/3/" + UUID_PATTERN + "\\.png"), keys.get(1));
        assertEquals("image/jpeg", storage.contentTypeOf(keys.get(0)));
        assertEquals("image/png", storage.contentTypeOf(keys.get(1)));
    }

    @Test
    @DisplayName("key 앞부분은 용도를 따른다")
    void handle_prefixFollowsPurpose() {
        List<String> keys = handler.handle(new UploadImagesCommand(3L, "CHAT", List.of(upload(ImageBytes.WEBP))));

        assertTrue(keys.get(0).matches("chat/tmp/3/" + UUID_PATTERN + "\\.webp"), keys.get(0));
    }

    @Test
    @DisplayName("한 장이라도 지원하지 않는 형식이면 아무것도 저장하지 않는다")
    void handle_unsupported_storesNothing() {
        UploadImagesCommand command = new UploadImagesCommand(3L, "POST",
                List.of(upload(ImageBytes.JPEG), upload(ImageBytes.GIF)));

        UnsupportedImageTypeException e = assertThrows(UnsupportedImageTypeException.class,
                () -> handler.handle(command));

        assertTrue(e.getMessage().startsWith("2번째 파일"));
        assertTrue(storage.keys().isEmpty());
    }

    @Test
    @DisplayName("한 장이라도 10MB를 넘으면 아무것도 저장하지 않는다")
    void handle_tooLarge_storesNothing() {
        ImageUpload large = new ImageUpload(10L * 1024 * 1024 + 1, () -> new ByteArrayInputStream(ImageBytes.JPEG));
        UploadImagesCommand command = new UploadImagesCommand(3L, "POST", List.of(upload(ImageBytes.PNG), large));

        assertThrows(ImageTooLargeException.class, () -> handler.handle(command));
        assertTrue(storage.keys().isEmpty());
    }

    @Test
    @DisplayName("저장 전에 메타데이터를 지워 GPS는 남지 않고 회전 값은 남는다")
    void handle_stripsMetadata() {
        byte[] jpeg = jpegWithGps();

        String key = handler.handle(new UploadImagesCommand(3L, "POST", List.of(upload(jpeg)))).get(0);

        byte[] stored = storage.contentOf(key);
        assertFalse(new String(stored, StandardCharsets.ISO_8859_1).contains("GPS-37.5563"));
        assertTrue(new String(stored, StandardCharsets.ISO_8859_1).contains("Exif"));
        assertTrue(stored.length < jpeg.length);
    }

    @Test
    @DisplayName("메타데이터 구조가 깨졌으면 업로드를 막지 않고 원본 그대로 저장한다")
    void handle_malformedMetadata_storesOriginal() {
        String key = handler.handle(new UploadImagesCommand(3L, "POST", List.of(upload(ImageBytes.JPEG)))).get(0);

        assertArrayEquals(ImageBytes.JPEG, storage.contentOf(key));
    }

    private static byte[] jpegWithGps() {
        byte[] tiff = ByteBuffer.allocate(8 + 2 + 2 * 12 + 4)
                .put(new byte[]{'M', 'M'}).putShort((short) 42).putInt(8)
                .putShort((short) 2)
                .putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) 6).putShort((short) 0)
                .putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(100)
                .putInt(0)
                .array();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xD8});
        writeSegment(out, 0xE1, concat("Exif\0\0".getBytes(StandardCharsets.ISO_8859_1), tiff,
                "GPS-37.5563-126.9236".getBytes(StandardCharsets.ISO_8859_1)));
        writeSegment(out, 0xDB, new byte[]{0, 1, 2});
        writeSegment(out, 0xDA, new byte[]{1, 1, 0, 0, 63, 0});
        out.writeBytes(new byte[]{0x12, 0x34, (byte) 0xFF, 0x00, 0x56, (byte) 0xFF, (byte) 0xD9});
        return out.toByteArray();
    }

    private static void writeSegment(ByteArrayOutputStream out, int marker, byte[] payload) {
        int length = payload.length + 2;
        out.write(0xFF);
        out.write(marker);
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.writeBytes(payload);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    private static ImageUpload upload(byte[] content) {
        return new ImageUpload(content.length, () -> new ByteArrayInputStream(content));
    }
}
