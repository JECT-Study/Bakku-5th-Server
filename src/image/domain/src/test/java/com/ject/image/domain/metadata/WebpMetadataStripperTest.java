package com.ject.image.domain.metadata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WebpMetadataStripperTest {

    private static final String GPS_MARK = "GPS-37.5563-126.9236";
    private static final int EXIF_FLAG = 0x08;
    private static final int XMP_FLAG = 0x04;
    private static final int ICC_FLAG = 0x20;
    private static final byte[] IMAGE_DATA = ascii("fake-vp8-bitstream");

    @Test
    @DisplayName("EXIF는 회전 값만 남기고, XMP · 끝 뒤 데이터는 빼고, VP8X 플래그 · 전체 크기를 맞추고, 이미지 청크는 그대로 둔다")
    void strip_extended() {
        // given
        byte[] original = webp(6, true);

        // when
        byte[] stripped = WebpMetadataStripper.strip(original);

        // then
        assertFalse(new String(stripped, StandardCharsets.ISO_8859_1).contains(GPS_MARK));
        assertEquals(List.of("VP8X", "ICCP", "VP8 ", "EXIF"), chunkTypes(stripped));
        assertEquals(Optional.of(6), ExifOrientation.read(chunkData(stripped, "EXIF")));
        int flags = chunkData(stripped, "VP8X")[0] & 0xFF;
        assertEquals(EXIF_FLAG | ICC_FLAG, flags);
        assertEquals(stripped.length - 8, riffSize(stripped));
        assertArrayEquals(IMAGE_DATA, chunkData(stripped, "VP8 "));
    }

    @Test
    @DisplayName("회전 값이 없으면 EXIF 청크와 EXIF 플래그를 뺀다")
    void strip_noOrientation_dropsExif() {
        byte[] stripped = WebpMetadataStripper.strip(webp(null, true));

        assertEquals(List.of("VP8X", "ICCP", "VP8 "), chunkTypes(stripped));
        assertEquals(ICC_FLAG, chunkData(stripped, "VP8X")[0] & 0xFF);
        assertEquals(stripped.length - 8, riffSize(stripped));
    }

    @Test
    @DisplayName("단순 형식(VP8X 없음)은 메타데이터 자리가 없어 내용이 그대로다")
    void strip_simple_unchanged() {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeChunk(body, "VP8 ", IMAGE_DATA);
        byte[] simple = riff(body.toByteArray());

        assertArrayEquals(simple, WebpMetadataStripper.strip(simple));
    }

    @Test
    @DisplayName("RIFF · 청크 크기가 파일을 넘으면 예외")
    void strip_malformed_throws() {
        byte[] original = webp(6, false);

        assertThrows(ImageMetadataException.class,
                () -> WebpMetadataStripper.strip(Arrays.copyOf(original, 40)));
        assertThrows(ImageMetadataException.class,
                () -> WebpMetadataStripper.strip(ascii("RIFF")));
        assertThrows(ImageMetadataException.class,
                () -> WebpMetadataStripper.strip(ascii("RIFF\0\0\0\0WEBPVP8 ")));
    }

    private static byte[] webp(Integer orientation, boolean trailer) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        byte[] vp8x = new byte[10];
        vp8x[0] = (byte) (EXIF_FLAG | XMP_FLAG | ICC_FLAG);
        writeChunk(body, "VP8X", vp8x);
        writeChunk(body, "ICCP", ascii("fake-icc"));
        writeChunk(body, "VP8 ", IMAGE_DATA);
        byte[] tiff = orientation == null
                ? ExifOrientationTest.tiff(ByteOrder.BIG_ENDIAN,
                ExifOrientationTest.entry(0x8825, (short) 4, 1, 100))
                : ExifOrientationTest.tiff(ByteOrder.BIG_ENDIAN,
                ExifOrientationTest.entry(0x0112, (short) 3, 1, orientation),
                ExifOrientationTest.entry(0x8825, (short) 4, 1, 100));
        writeChunk(body, "EXIF", concat(tiff, ascii(GPS_MARK + "!")));
        writeChunk(body, "XMP ", ascii("<x:xmpmeta>" + GPS_MARK + "</x:xmpmeta>"));
        byte[] file = riff(body.toByteArray());
        return trailer ? concat(file, ascii("TRAILER" + GPS_MARK)) : file;
    }

    private static byte[] riff(byte[] body) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(ascii("RIFF"));
        out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(4 + body.length).array());
        out.writeBytes(ascii("WEBP"));
        out.writeBytes(body);
        return out.toByteArray();
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
        out.writeBytes(ascii(type));
        out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(data.length).array());
        out.writeBytes(data);
        if (data.length % 2 == 1) {
            out.write(0);
        }
    }

    private static List<String> chunkTypes(byte[] webp) {
        List<String> types = new ArrayList<>();
        int offset = 12;
        while (offset + 8 <= webp.length) {
            int size = ByteBuffer.wrap(webp, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
            types.add(new String(webp, offset, 4, StandardCharsets.US_ASCII));
            offset += 8 + size + (size % 2);
        }
        return types;
    }

    private static byte[] chunkData(byte[] webp, String type) {
        int offset = 12;
        while (offset + 8 <= webp.length) {
            int size = ByteBuffer.wrap(webp, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
            if (new String(webp, offset, 4, StandardCharsets.US_ASCII).equals(type)) {
                return Arrays.copyOfRange(webp, offset + 8, offset + 8 + size);
            }
            offset += 8 + size + (size % 2);
        }
        return new byte[0];
    }

    private static int riffSize(byte[] webp) {
        return ByteBuffer.wrap(webp, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }
}
