package com.ject.image.domain.metadata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JpegMetadataStripperTest {

    private static final String GPS_MARK = "GPS-37.5563-126.9236";

    @Test
    @DisplayName("EXIF는 회전 값만 남기고, XMP · 주석 · 기타 APP · 끝 뒤 데이터는 빼고, ICC · 픽셀은 그대로 둔다")
    void strip_keepsOrientationAndPixels() throws IOException {
        // given
        byte[] original = jpegWithMetadata(6);

        // when
        byte[] stripped = JpegMetadataStripper.strip(original);

        // then
        String text = new String(stripped, StandardCharsets.ISO_8859_1);
        assertFalse(text.contains(GPS_MARK));
        assertFalse(text.contains("x:xmpmeta"));
        assertFalse(text.contains("secret comment"));
        assertFalse(text.contains("APP5 data"));
        assertFalse(text.contains("TRAILER"));
        assertTrue(text.contains("ICC_PROFILE"));
        assertEquals(Optional.of(6), ExifOrientation.read(exifPayload(stripped)));
        assertArrayEquals(scanData(original), scanData(stripped));
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(stripped));
        assertNotNull(decoded);
        assertEquals(8, decoded.getWidth());
    }

    @Test
    @DisplayName("회전 값이 없으면 EXIF 구간을 통째로 뺀다")
    void strip_noOrientation_dropsExif() throws IOException {
        byte[] stripped = JpegMetadataStripper.strip(jpegWithMetadata(null));

        assertFalse(new String(stripped, StandardCharsets.ISO_8859_1).contains("Exif"));
        assertNotNull(ImageIO.read(new ByteArrayInputStream(stripped)));
    }

    @Test
    @DisplayName("메타데이터가 없는 JPEG는 내용이 그대로다")
    void strip_plainJpeg_unchanged() throws IOException {
        byte[] plain = plainJpeg();

        assertArrayEquals(plain, JpegMetadataStripper.strip(plain));
    }

    @Test
    @DisplayName("구간 길이가 파일을 넘는 등 구조가 깨졌으면 예외")
    void strip_malformed_throws() throws IOException {
        byte[] original = jpegWithMetadata(6);

        assertThrows(ImageMetadataException.class,
                () -> JpegMetadataStripper.strip(Arrays.copyOf(original, 30)));
        assertThrows(ImageMetadataException.class,
                () -> JpegMetadataStripper.strip(new byte[]{(byte) 0xFF, (byte) 0xD8, 0x00, 0x01}));
    }

    private static byte[] jpegWithMetadata(Integer orientation) throws IOException {
        byte[] plain = plainJpeg();
        int afterApp0 = 4 + (((plain[4] & 0xFF) << 8) | (plain[5] & 0xFF));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(plain, 0, afterApp0);
        byte[] tiff = orientation == null
                ? ExifOrientationTest.tiff(ByteOrder.BIG_ENDIAN,
                ExifOrientationTest.entry(0x8825, (short) 4, 1, 100))
                : ExifOrientationTest.tiff(ByteOrder.BIG_ENDIAN,
                ExifOrientationTest.entry(0x0112, (short) 3, 1, orientation),
                ExifOrientationTest.entry(0x8825, (short) 4, 1, 100));
        writeSegment(out, 0xE1, concat(ascii("Exif\0\0"), tiff, ascii(GPS_MARK)));
        writeSegment(out, 0xE1, ascii("http://ns.adobe.com/xap/1.0/\0<x:xmpmeta>" + GPS_MARK + "</x:xmpmeta>"));
        writeSegment(out, 0xE2, ascii("ICC_PROFILE\0\1\1fake-profile"));
        writeSegment(out, 0xE5, ascii("APP5 data"));
        writeSegment(out, 0xFE, ascii("secret comment"));
        out.write(plain, afterApp0, plain.length - afterApp0);
        out.writeBytes(ascii("TRAILER" + GPS_MARK));
        return out.toByteArray();
    }

    private static byte[] plainJpeg() throws IOException {
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, 0xFF0000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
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

    private static byte[] exifPayload(byte[] jpeg) {
        int offset = 2;
        while (offset < jpeg.length) {
            int marker = jpeg[offset + 1] & 0xFF;
            int length = ((jpeg[offset + 2] & 0xFF) << 8) | (jpeg[offset + 3] & 0xFF);
            if (marker == 0xE1) {
                return Arrays.copyOfRange(jpeg, offset + 4, offset + 2 + length);
            }
            if (marker == 0xDA) {
                break;
            }
            offset += 2 + length;
        }
        return new byte[0];
    }

    private static byte[] scanData(byte[] jpeg) {
        int offset = 2;
        while (offset < jpeg.length) {
            int marker = jpeg[offset + 1] & 0xFF;
            int length = ((jpeg[offset + 2] & 0xFF) << 8) | (jpeg[offset + 3] & 0xFF);
            if (marker == 0xDA) {
                int end = offset;
                while (!((jpeg[end] & 0xFF) == 0xFF && (jpeg[end + 1] & 0xFF) == 0xD9)) {
                    end++;
                }
                return Arrays.copyOfRange(jpeg, offset, end + 2);
            }
            offset += 2 + length;
        }
        return new byte[0];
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
