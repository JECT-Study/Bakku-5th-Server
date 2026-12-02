package com.ject.image.domain.metadata;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Optional;

public final class ExifOrientation {

    private static final byte[] EXIF_PREFIX = {'E', 'x', 'i', 'f', 0, 0};
    private static final int TIFF_MAGIC = 42;
    private static final int ORIENTATION_TAG = 0x0112;
    private static final short SHORT_TYPE = 3;
    private static final int HEADER_SIZE = 8;
    private static final int ENTRY_SIZE = 12;
    private static final int MIN_ORIENTATION = 1;
    private static final int MAX_ORIENTATION = 8;

    private ExifOrientation() {
    }

    public static Optional<Integer> read(byte[] exif) {
        byte[] tiff = withoutExifPrefix(exif);
        if (tiff.length < HEADER_SIZE) {
            return Optional.empty();
        }
        ByteBuffer buffer = ByteBuffer.wrap(tiff);
        if (tiff[0] == 'I' && tiff[1] == 'I') {
            buffer.order(ByteOrder.LITTLE_ENDIAN);
        } else if (tiff[0] == 'M' && tiff[1] == 'M') {
            buffer.order(ByteOrder.BIG_ENDIAN);
        } else {
            return Optional.empty();
        }
        if (buffer.getShort(2) != TIFF_MAGIC) {
            return Optional.empty();
        }
        long ifdOffset = Integer.toUnsignedLong(buffer.getInt(4));
        if (ifdOffset + 2 > tiff.length) {
            return Optional.empty();
        }
        int count = Short.toUnsignedInt(buffer.getShort((int) ifdOffset));
        for (int i = 0; i < count; i++) {
            long entry = ifdOffset + 2 + (long) i * ENTRY_SIZE;
            if (entry + ENTRY_SIZE > tiff.length) {
                return Optional.empty();
            }
            if (Short.toUnsignedInt(buffer.getShort((int) entry)) == ORIENTATION_TAG) {
                if (buffer.getShort((int) entry + 2) != SHORT_TYPE) {
                    return Optional.empty();
                }
                int value = Short.toUnsignedInt(buffer.getShort((int) entry + 8));
                return value >= MIN_ORIENTATION && value <= MAX_ORIENTATION ? Optional.of(value) : Optional.empty();
            }
        }
        return Optional.empty();
    }

    public static byte[] write(int orientation) {
        return ByteBuffer.allocate(HEADER_SIZE + 2 + ENTRY_SIZE + 4)
                .order(ByteOrder.BIG_ENDIAN)
                .put(new byte[]{'M', 'M'})
                .putShort((short) TIFF_MAGIC)
                .putInt(HEADER_SIZE)
                .putShort((short) 1)
                .putShort((short) ORIENTATION_TAG)
                .putShort(SHORT_TYPE)
                .putInt(1)
                .putShort((short) orientation)
                .putShort((short) 0)
                .putInt(0)
                .array();
    }

    private static byte[] withoutExifPrefix(byte[] exif) {
        if (exif.length >= EXIF_PREFIX.length
                && Arrays.equals(exif, 0, EXIF_PREFIX.length, EXIF_PREFIX, 0, EXIF_PREFIX.length)) {
            return Arrays.copyOfRange(exif, EXIF_PREFIX.length, exif.length);
        }
        return exif;
    }
}
