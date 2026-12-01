package com.leadflow.storage;

import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Local filesystem implementation of {@link StorageService} for local development and tests.
 */
@Service
@EnableConfigurationProperties(StorageProperties.class)
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private final Path rootDir;

    public LocalStorageService(StorageProperties properties) {
        this.rootDir = Paths.get(properties.getLocalDir()).toAbsolutePath().normalize();
    }

    @Override
    public String store(String keyPrefix, String originalFilename, InputStream content) {
        String safePrefix = sanitizeSegment(keyPrefix);
        String safeName = sanitizeFilename(originalFilename);
        String key = (safePrefix.isEmpty() ? "" : safePrefix + "/") + UUID.randomUUID() + "-" + safeName;

        Path target = resolveSafe(key);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
            return key;
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_WRITE_FAILED", "Failed to store file");
        }
    }

    @Override
    public byte[] load(String storedFileKey) {
        Path target = resolveSafe(storedFileKey);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Stored file not found");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_READ_FAILED", "Failed to read stored file");
        }
    }

    @Override
    public void delete(String storedFileKey) {
        if (storedFileKey == null || storedFileKey.isBlank()) {
            return;
        }
        Path target = resolveSafe(storedFileKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_DELETE_FAILED", "Failed to delete stored file");
        }
    }

    private Path resolveSafe(String key) {
        if (key == null || key.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_KEY", "Storage key is required");
        }
        Path resolved = rootDir.resolve(key).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_KEY", "Invalid storage key path");
        }
        return resolved;
    }

    private String sanitizeSegment(String segment) {
        if (segment == null || segment.isBlank()) {
            return "";
        }
        return segment.replace("\\", "/")
                .replaceAll("\\.\\.+", "")
                .replaceAll("[^a-zA-Z0-9/_-]", "_")
                .replaceAll("^/+|/+$", "");
    }

    private String sanitizeFilename(String filename) {
        String base = filename == null ? "upload.csv" : Paths.get(filename).getFileName().toString();
        String cleaned = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isBlank() ? "upload.csv" : cleaned;
    }
}
