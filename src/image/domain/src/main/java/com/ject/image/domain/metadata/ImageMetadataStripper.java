package com.ject.image.domain.metadata;

import com.ject.image.domain.domain.ImageFormat;

public final class ImageMetadataStripper {

    private ImageMetadataStripper() {
    }

    public static byte[] strip(ImageFormat format, byte[] content) {
        return switch (format) {
            case JPEG -> JpegMetadataStripper.strip(content);
            case PNG -> PngMetadataStripper.strip(content);
            case WEBP -> WebpMetadataStripper.strip(content);
        };
    }
}
