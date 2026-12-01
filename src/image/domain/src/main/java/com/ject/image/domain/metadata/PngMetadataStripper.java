package com.ject.image.domain.metadata;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.zip.CRC32;

public final class PngMetadataStripper {

    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final int CHUNK_OVERHEAD = 12;
    private static final String EXIF = "eXIf";
    private static final String END = "IEND";
    private static final Set<String> DROPPED = Set.of("tEXt", "iTXt", "zTXt", "tIME");

    private PngMetadataStripper() {
    }

    public static byte[] strip(byte[] png) {
        if (png.length < SIGNATURE.length
                || !Arrays.equals(png, 0, SIGNATURE.length, SIGNATURE, 0, SIGNATURE.length)) {
            throw new ImageMetadataException("PNG 시그니처가 없습니다.");
        }
        ByteBuffer buffer = ByteBuffer.wrap(png);
        ByteArrayOutputStream out = new ByteArrayOutputStream(png.length);
        out.write(png, 0, SIGNATURE.length);
        int offset = SIGNATURE.length;
        while (true) {
            if (offset + CHUNK_OVERHEAD > png.length) {
                throw new ImageMetadataException("PNG 끝(IEND)이 없습니다. offset=" + offset);
            }
            long length = Integer.toUnsignedLong(buffer.getInt(offset));
            long end = offset + CHUNK_OVERHEAD + length;
            if (end > png.length) {
                throw new ImageMetadataException("PNG 청크 길이가 파일을 넘습니다. offset=" + offset);
            }
            String type = new String(png, offset + 4, 4, StandardCharsets.US_ASCII);
            if (type.equals(EXIF)) {
                byte[] data = Arrays.copyOfRange(png, offset + 8, offset + 8 + (int) length);
                ExifOrientation.read(data).ifPresent(value -> writeChunk(out, EXIF, ExifOrientation.write(value)));
            } else if (!DROPPED.contains(type)) {
                out.write(png, offset, (int) (end - offset));
            }
            offset = (int) end;
            if (type.equals(END)) {
                return out.toByteArray();
            }
        }
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt(data.length).array());
        out.writeBytes(typeBytes);
        out.writeBytes(data);
        out.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }
}
