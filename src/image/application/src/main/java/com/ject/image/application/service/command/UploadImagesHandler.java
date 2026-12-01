package com.ject.image.application.service.command;

import com.ject.common.core.cqrs.command.CommandHandler;
import com.ject.image.application.dto.ImageUpload;
import com.ject.image.application.dto.command.UploadImagesCommand;
import com.ject.image.application.port.ImageStorage;
import com.ject.image.application.service.ImageFileValidator;
import com.ject.image.domain.domain.ImageFormat;
import com.ject.image.domain.domain.ImageKey;
import com.ject.image.domain.domain.ImagePurpose;
import com.ject.image.domain.metadata.ImageMetadataException;
import com.ject.image.domain.metadata.ImageMetadataStripper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UploadImagesHandler implements CommandHandler<UploadImagesCommand, List<String>> {

    private static final Logger log = LoggerFactory.getLogger(UploadImagesHandler.class);

    private final ImageFileValidator imageFileValidator;
    private final ImageStorage imageStorage;

    @Override
    public List<String> handle(UploadImagesCommand command) {
        ImagePurpose purpose = ImagePurpose.valueOf(command.purpose());
        List<ImageUpload> files = command.files();

        List<ImageFormat> formats = new ArrayList<>();
        for (int i = 0; i < files.size(); i++) {
            ImageUpload file = files.get(i);
            formats.add(imageFileValidator.validate(i + 1, file.size(), readHeader(file)));
        }

        List<String> keys = new ArrayList<>();
        for (int i = 0; i < files.size(); i++) {
            ImageFormat format = formats.get(i);
            ImageKey key = ImageKey.newTmp(purpose, command.memberId(), format);
            store(key, files.get(i), format);
            keys.add(key.value());
        }
        return keys;
    }

    private void store(ImageKey key, ImageUpload file, ImageFormat format) {
        byte[] content = stripMetadata(key, format, readAll(file));
        imageStorage.put(key.value(), new ByteArrayInputStream(content), content.length, format.getContentType());
    }

    private static byte[] stripMetadata(ImageKey key, ImageFormat format, byte[] content) {
        try {
            return ImageMetadataStripper.strip(format, content);
        } catch (ImageMetadataException e) {
            log.warn("이미지 메타데이터 구조가 깨져 원본을 저장합니다. key={}, reason={}", key.value(), e.getMessage());
            return content;
        }
    }

    private static byte[] readAll(ImageUpload file) {
        try (InputStream content = file.opener().open()) {
            return content.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] readHeader(ImageUpload file) {
        try (InputStream content = file.opener().open()) {
            return content.readNBytes(ImageFormat.HEADER_SIZE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
