package com.leadflow.storage;

import java.io.InputStream;

/**
 * Provider-agnostic file storage abstraction (local filesystem in dev, S3 in production).
 */
public interface StorageService {

    /**
     * Stores file content and returns a relative, provider-agnostic {@code storedFileKey}.
     */
    String store(String keyPrefix, String originalFilename, InputStream content);

    /**
     * Loads the raw bytes for a previously stored {@code storedFileKey}.
     */
    byte[] load(String storedFileKey);

    /**
     * Deletes a previously stored object if it exists.
     */
    void delete(String storedFileKey);
}
