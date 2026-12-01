package com.ject.image.domain.metadata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PngMetadataStripperTest {

    private static final String GPS_MARK = "GPS-37.5563-126.9236";

    @Test
    @DisplayName("eXIf는 회전 값만 남기고, 텍스트 · 시각 청크와 끝 뒤 데이터는 빼고, 이미지 청크는 그대로 둔다")
    void strip_keepsOrientationAndImage() throws IOException {
        // given
        byte[] original = pngWithMetadata(6);

        // when
        byte[] stripped = PngMetadataStripper.strip(original);

        // then
        assertFalse(new String(stripped, StandardCharsets.ISO_8859_1).contains(GPS_MARK));
        List<String> types = chunkTypes(stripped);
        assertFalse(types.contains("tEXt"));
        assertFalse(types.contains("iTXt"));
        assertFalse(types.contains("zTXt"));
        assertFalse(types.contains("tIME"));
        assertEquals(Optional.of(6), ExifOrientation.read(chunkData(stripped, "eXIf")));
        assertCrcValid(stripped);
        assertArrayEquals(chunkData(original, "IDAT"), chunkData(stripped, "IDAT"));
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(stripped));
        assertNotNull(decoded);
        assertEquals(8, decoded.getWidth());
    }

    @Test
    @DisplayName("회전 값이 없으면 eXIf 청크를 뺀다")
    void strip_noOrientation_dropsExif() throws IOException {
        byte[] stripped = PngMetadataStripper.strip(pngWithMetadata(null));

        assertFalse(chunkTypes(stripped).contains("eXIf"));
        assertNotNull(ImageIO.read(new ByteArrayInputStream(stripped)));
    }

    @Test
    @DisplayName("메타데이터가 없는 PNG는 내용이 그대로다")
    void strip_plainPng_unchanged() throws IOException {
        byte[] plain = plainPng();

        assertArrayEquals(plain, PngMetadataStripper.strip(plain));
    }

    @Test
    @DisplayName("청크 길이가 파일을 넘거나 IEND가 없으면 예외")
    void strip_malformed_throws() throws IOException {
        byte[] original = pngWithMetadata(6);

        assertThrows(ImageMetadataException.class,
                () -> PngMetadataStripper.strip(Arrays.copyOf(original, 40)));
        assertThrows(ImageMetadataException.class,
                () -> PngMetadataStripper.strip(Arrays.copyOf(original, 8)));
    }

    private static byte[] pngWithMetadata(Integer orientation) throws IOException {
        byte[] plain = plainPng();
        int afterIhdr = 8 + 12 + 13;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(plain, 0, afterIhdr);
        byte[] tiff = orientation == null
                ? ExifOrientationTest.tiff(ByteOrder.BIG_ENDIAN,
                ExifOrientationTest.entry(0x8825, (short) 4, 1, 100))
                : ExifOrientationTest.tiff(ByteOrder.BIG_ENDIAN,
                ExifOrientationTest.entry(0x0112, (short) 3, 1, orientation),
                ExifOrientationTest.entry(0x8825, (short) 4, 1, 100));
        writeChunk(out, "eXIf", concat(tiff, ascii(GPS_MARK)));
        writeChunk(out, "tEXt", ascii("Location\0" + GPS_MARK));
        writeChunk(out, "iTXt", ascii("XML:com.adobe.xmp\0\0\0\0\0" + GPS_MARK));
        writeChunk(out, "zTXt", ascii("Comment\0\0compressed"));
        writeChunk(out, "tIME", new byte[]{0x07, (byte) 0xEA, 11, 30, 12, 0, 0});
        out.write(plain, afterIhdr, plain.length - afterIhdr);
        out.writeBytes(ascii("TRAILER" + GPS_MARK));
        return out.toByteArray();
    }

    private static byte[] plainPng() throws IOException {
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, 0xFF0000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] typeBytes = ascii(type);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt(data.length).array());
        out.writeBytes(typeBytes);
        out.writeBytes(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static List<String> chunkTypes(byte[] png) {
        List<String> types = new ArrayList<>();
        ByteBuffer buffer = ByteBuffer.wrap(png);
        int offset = 8;
        while (offset + 8 <= png.length) {
            int length = buffer.getInt(offset);
            types.add(new String(png, offset + 4, 4, StandardCharsets.US_ASCII));
            offset += 12 + length;
        }
        return types;
    }

    private static byte[] chunkData(byte[] png, String type) {
        ByteBuffer buffer = ByteBuffer.wrap(png);
        int offset = 8;
        while (offset + 8 <= png.length) {
            int length = buffer.getInt(offset);
            if (new String(png, offset + 4, 4, StandardCharsets.US_ASCII).equals(type)) {
                return Arrays.copyOfRange(png, offset + 8, offset + 8 + length);
            }
            offset += 12 + length;
        }
        return new byte[0];
    }

    private static void assertCrcValid(byte[] png) {
        ByteBuffer buffer = ByteBuffer.wrap(png);
        int offset = 8;
        while (offset + 8 <= png.length) {
            int length = buffer.getInt(offset);
            CRC32 crc = new CRC32();
            crc.update(png, offset + 4, 4 + length);
            assertEquals((int) crc.getValue(), buffer.getInt(offset + 8 + length));
            offset += 12 + length;
        }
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
