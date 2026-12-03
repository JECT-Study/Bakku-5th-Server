package com.ject.support;

import com.ject.image.application.dto.StoredImage;
import com.ject.image.application.port.ImageStorage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class IntegrationImageStorage implements ImageStorage {

    private final Map<String, StoredObject> objects = new ConcurrentHashMap<>();

    @Override
    public void put(String key, InputStream content, long size, String contentType) {
        try {
            objects.put(key, new StoredObject(content.readAllBytes(), contentType));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public void put(String key, byte[] content, String contentType) {
        objects.put(key, new StoredObject(content, contentType));
    }

    @Override
    public Optional<StoredImage> get(String key) {
        return Optional.ofNullable(objects.get(key))
                .map(object -> new StoredImage(
                        new ByteArrayInputStream(object.content()), object.content().length, object.contentType()));
    }

    @Override
    public boolean exists(String key) {
        return objects.containsKey(key);
    }

    @Override
    public void copy(String fromKey, String toKey) {
        StoredObject object = objects.get(fromKey);
        if (object == null) {
            throw new IllegalStateException("없는 테스트 이미지를 복사했습니다. key=" + fromKey);
        }
        objects.put(toKey, object);
    }

    @Override
    public void delete(String key) {
        objects.remove(key);
    }

    private record StoredObject(byte[] content, String contentType) {
    }
}
