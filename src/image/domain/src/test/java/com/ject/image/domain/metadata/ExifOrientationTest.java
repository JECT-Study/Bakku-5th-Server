package com.ject.image.domain.metadata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExifOrientationTest {

    private static final int ORIENTATION = 0x0112;
    private static final int GPS_IFD = 0x8825;
    private static final int MAKE = 0x010F;
    private static final short SHORT = 3;
    private static final short LONG = 4;
    private static final short ASCII = 2;

    @Test
    @DisplayName("빅 엔디언 TIFF에서 다른 태그 사이에 있는 회전 값을 읽는다")
    void read_bigEndian() {
        byte[] tiff = tiff(ByteOrder.BIG_ENDIAN,
                entry(MAKE, ASCII, 4, 0), entry(ORIENTATION, SHORT, 1, 6), entry(GPS_IFD, LONG, 1, 100));

        assertEquals(Optional.of(6), ExifOrientation.read(tiff));
    }

    @Test
    @DisplayName("리틀 엔디언 TIFF에서도 회전 값을 읽는다")
    void read_littleEndian() {
        byte[] tiff = tiff(ByteOrder.LITTLE_ENDIAN, entry(ORIENTATION, SHORT, 1, 8));

        assertEquals(Optional.of(8), ExifOrientation.read(tiff));
    }

    @Test
    @DisplayName("앞에 Exif\\0\\0이 붙어 있어도 읽는다 (JPEG APP1 · 일부 WEBP)")
    void read_withExifPrefix() {
        byte[] tiff = tiff(ByteOrder.BIG_ENDIAN, entry(ORIENTATION, SHORT, 1, 3));
        byte[] prefixed = concat("Exif\0\0".getBytes(StandardCharsets.US_ASCII), tiff);

        assertEquals(Optional.of(3), ExifOrientation.read(prefixed));
    }

    @Test
    @DisplayName("회전 태그가 없거나, 값이 1~8이 아니거나, 구조가 깨졌으면 없음")
    void read_missingOrInvalid() {
        assertEquals(Optional.empty(), ExifOrientation.read(tiff(ByteOrder.BIG_ENDIAN, entry(MAKE, ASCII, 4, 0))));
        assertEquals(Optional.empty(), ExifOrientation.read(tiff(ByteOrder.BIG_ENDIAN, entry(ORIENTATION, SHORT, 1, 9))));
        assertEquals(Optional.empty(), ExifOrientation.read(new byte[]{'M', 'M', 0, 42}));
        assertEquals(Optional.empty(), ExifOrientation.read("not exif".getBytes(StandardCharsets.US_ASCII)));
        byte[] truncated = tiff(ByteOrder.BIG_ENDIAN, entry(ORIENTATION, SHORT, 1, 6));
        assertEquals(Optional.empty(), ExifOrientation.read(Arrays.copyOf(truncated, truncated.length - 10)));
    }

    @Test
    @DisplayName("회전 값 하나만 든 TIFF를 만들고, 다시 읽으면 같은 값이다")
    void write_roundTrip() {
        byte[] written = ExifOrientation.write(6);

        assertEquals(26, written.length);
        assertEquals(Optional.of(6), ExifOrientation.read(written));
    }

    static byte[] tiff(ByteOrder order, byte[]... entries) {
        ByteBuffer buffer = ByteBuffer.allocate(8 + 2 + entries.length * 12 + 4).order(order);
        buffer.put(order == ByteOrder.BIG_ENDIAN ? new byte[]{'M', 'M'} : new byte[]{'I', 'I'});
        buffer.putShort((short) 42);
        buffer.putInt(8);
        buffer.putShort((short) entries.length);
        for (byte[] entry : entries) {
            ByteBuffer read = ByteBuffer.wrap(entry);
            buffer.putShort(read.getShort());
            buffer.putShort(read.getShort());
            buffer.putInt(read.getInt());
            short type = ByteBuffer.wrap(entry, 2, 2).getShort();
            int value = ByteBuffer.wrap(entry, 8, 4).getInt();
            if (type == SHORT) {
                buffer.putShort((short) value);
                buffer.putShort((short) 0);
            } else {
                buffer.putInt(value);
            }
        }
        buffer.putInt(0);
        return buffer.array();
    }

    static byte[] entry(int tag, short type, int count, int value) {
        return ByteBuffer.allocate(12).putShort((short) tag).putShort(type).putInt(count).putInt(value).array();
    }

    private static byte[] concat(byte[] a, byte[] b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(a);
        out.writeBytes(b);
        return out.toByteArray();
    }
}
