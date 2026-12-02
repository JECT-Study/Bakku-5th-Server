package com.ject.image.domain.metadata;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

public final class JpegMetadataStripper {

    private static final int MARKER_PREFIX = 0xFF;
    private static final int SOI = 0xD8;
    private static final int EOI = 0xD9;
    private static final int SOS = 0xDA;
    private static final int APP0 = 0xE0;
    private static final int APP1 = 0xE1;
    private static final int APP2 = 0xE2;
    private static final int APP14 = 0xEE;
    private static final int APP15 = 0xEF;
    private static final int COM = 0xFE;
    private static final int TEM = 0x01;
    private static final int RST0 = 0xD0;
    private static final int RST7 = 0xD7;
    private static final byte[] EXIF_PREFIX = {'E', 'x', 'i', 'f', 0, 0};
    private static final byte[] ICC_PREFIX = "ICC_PROFILE\0".getBytes(StandardCharsets.US_ASCII);

    private JpegMetadataStripper() {
    }

    public static byte[] strip(byte[] jpeg) {
        if (jpeg.length < 4 || unsigned(jpeg[0]) != MARKER_PREFIX || unsigned(jpeg[1]) != SOI) {
            throw new ImageMetadataException("JPEG 시작(SOI)이 없습니다.");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(jpeg.length);
        out.write(jpeg, 0, 2);
        int offset = 2;
        while (true) {
            if (offset + 1 >= jpeg.length || unsigned(jpeg[offset]) != MARKER_PREFIX) {
                throw new ImageMetadataException("JPEG 구간 표시가 없습니다. offset=" + offset);
            }
            int marker = unsigned(jpeg[offset + 1]);
            if (marker == MARKER_PREFIX) {
                offset++;
                continue;
            }
            if (marker == TEM || (marker >= RST0 && marker <= RST7)) {
                out.write(jpeg, offset, 2);
                offset += 2;
                continue;
            }
            if (marker == SOS) {
                int end = endOfImage(jpeg, offset);
                out.write(jpeg, offset, end - offset);
                return out.toByteArray();
            }
            if (offset + 4 > jpeg.length) {
                throw new ImageMetadataException("JPEG 구간 길이가 없습니다. offset=" + offset);
            }
            int length = (unsigned(jpeg[offset + 2]) << 8) | unsigned(jpeg[offset + 3]);
            int end = offset + 2 + length;
            if (length < 2 || end > jpeg.length) {
                throw new ImageMetadataException("JPEG 구간 길이가 파일을 넘습니다. offset=" + offset);
            }
            byte[] payload = Arrays.copyOfRange(jpeg, offset + 4, end);
            if (keeps(marker, payload)) {
                out.write(jpeg, offset, end - offset);
            } else if (marker == APP1 && startsWith(payload, EXIF_PREFIX)) {
                Optional<Integer> orientation = ExifOrientation.read(payload);
                orientation.ifPresent(value -> writeExif(out, value));
            }
            offset = end;
        }
    }

    private static boolean keeps(int marker, byte[] payload) {
        if (marker == APP0 || marker == APP14) {
            return true;
        }
        if (marker == APP2) {
            return startsWith(payload, ICC_PREFIX);
        }
        return (marker < APP0 || marker > APP15) && marker != COM;
    }

    private static void writeExif(ByteArrayOutputStream out, int orientation) {
        byte[] tiff = ExifOrientation.write(orientation);
        int length = 2 + EXIF_PREFIX.length + tiff.length;
        out.write(MARKER_PREFIX);
        out.write(APP1);
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.writeBytes(EXIF_PREFIX);
        out.writeBytes(tiff);
    }

    private static int endOfImage(byte[] jpeg, int from) {
        for (int i = from; i + 1 < jpeg.length; i++) {
            if (unsigned(jpeg[i]) == MARKER_PREFIX && unsigned(jpeg[i + 1]) == EOI) {
                return i + 2;
            }
        }
        throw new ImageMetadataException("JPEG 끝(EOI)이 없습니다.");
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(data, 0, prefix.length, prefix, 0, prefix.length);
    }

    private static int unsigned(byte value) {
        return value & 0xFF;
    }
}
