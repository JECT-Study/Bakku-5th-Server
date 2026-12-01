package com.ject.image.domain.metadata;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

public final class WebpMetadataStripper {

    private static final int RIFF_HEADER_SIZE = 12;
    private static final int CHUNK_HEADER_SIZE = 8;
    private static final String EXTENDED = "VP8X";
    private static final String EXIF = "EXIF";
    private static final String XMP = "XMP ";
    private static final int EXIF_FLAG = 0x08;
    private static final int XMP_FLAG = 0x04;

    private WebpMetadataStripper() {
    }

    public static byte[] strip(byte[] webp) {
        if (webp.length < RIFF_HEADER_SIZE
                || !ascii(webp, 0).equals("RIFF") || !ascii(webp, 8).equals("WEBP")) {
            throw new ImageMetadataException("WEBP 헤더가 없습니다.");
        }
        long riffEnd = 8 + Integer.toUnsignedLong(littleEndian(webp).getInt(4));
        if (riffEnd < RIFF_HEADER_SIZE || riffEnd > webp.length) {
            throw new ImageMetadataException("WEBP 전체 크기가 맞지 않습니다.");
        }
        if (riffEnd < RIFF_HEADER_SIZE + CHUNK_HEADER_SIZE || !ascii(webp, RIFF_HEADER_SIZE).equals(EXTENDED)) {
            return Arrays.copyOf(webp, (int) riffEnd);
        }

        ByteArrayOutputStream body = new ByteArrayOutputStream(webp.length);
        int extendedFlagsAt = -1;
        boolean exifWritten = false;
        int offset = RIFF_HEADER_SIZE;
        while (offset < riffEnd) {
            if (offset + CHUNK_HEADER_SIZE > riffEnd) {
                throw new ImageMetadataException("WEBP 청크 머리가 잘렸습니다. offset=" + offset);
            }
            String type = ascii(webp, offset);
            long size = Integer.toUnsignedLong(littleEndian(webp).getInt(offset + 4));
            long end = offset + CHUNK_HEADER_SIZE + size + (size % 2);
            if (offset + CHUNK_HEADER_SIZE + size > riffEnd) {
                throw new ImageMetadataException("WEBP 청크 크기가 파일을 넘습니다. offset=" + offset);
            }
            if (type.equals(EXIF)) {
                byte[] data = Arrays.copyOfRange(webp, offset + CHUNK_HEADER_SIZE, offset + CHUNK_HEADER_SIZE + (int) size);
                Optional<Integer> orientation = ExifOrientation.read(data);
                if (orientation.isPresent()) {
                    writeChunk(body, EXIF, ExifOrientation.write(orientation.get()));
                    exifWritten = true;
                }
            } else if (!type.equals(XMP)) {
                if (type.equals(EXTENDED)) {
                    extendedFlagsAt = body.size() + CHUNK_HEADER_SIZE;
                }
                body.write(webp, offset, (int) (Math.min(end, riffEnd) - offset));
            }
            offset = (int) end;
        }

        byte[] chunks = body.toByteArray();
        if (extendedFlagsAt >= 0) {
            int flags = chunks[extendedFlagsAt] & ~(EXIF_FLAG | XMP_FLAG);
            chunks[extendedFlagsAt] = (byte) (exifWritten ? flags | EXIF_FLAG : flags);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(RIFF_HEADER_SIZE + chunks.length);
        out.writeBytes("RIFF".getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(4 + chunks.length).array());
        out.writeBytes("WEBP".getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(chunks);
        return out.toByteArray();
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
        out.writeBytes(type.getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(data.length).array());
        out.writeBytes(data);
        if (data.length % 2 == 1) {
            out.write(0);
        }
    }

    private static ByteBuffer littleEndian(byte[] data) {
        return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static String ascii(byte[] data, int offset) {
        return new String(data, offset, 4, StandardCharsets.US_ASCII);
    }
}
