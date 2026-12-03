package com.leadflow.storage;

import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Private Amazon S3 implementation of {@link StorageService}.
 */
public class S3StorageService implements StorageService {

    private static final Pattern SAFE_PREFIX_SEGMENT = Pattern.compile("[a-zA-Z0-9_-]+");
    private static final Pattern GENERATED_FILENAME =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(?:\\.[a-z0-9]{1,10})?");

    private final String bucket;
    private final S3Client s3Client;

    public S3StorageService(StorageProperties properties, S3Client s3Client) {
        this.bucket = properties.getBucket();
        this.s3Client = s3Client;
    }

    @Override
    public String store(String keyPrefix, String originalFilename, InputStream content) {
        String key = createObjectKey(keyPrefix, originalFilename);
        Path temporaryFile = null;
        try {
            // Spool unknown-length input to disk so the SDK can stream the upload without buffering it in memory.
            temporaryFile = Files.createTempFile("leadflow-s3-upload-", ".tmp");
            Files.copy(content, temporaryFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType("application/octet-stream")
                            .build(),
                    RequestBody.fromFile(temporaryFile)
            );
            return key;
        } catch (IOException | SdkException ex) {
            throw new BusinessException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "STORAGE_WRITE_FAILED",
                    "Failed to store file"
            );
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException ex) {
                    throw new BusinessException(
                            HttpStatus.INTERNAL_SERVER_ERROR,
                            "STORAGE_TEMPORARY_FILE_CLEANUP_FAILED",
                            "Failed to clean up temporary storage file"
                    );
                }
            }
        }
    }

    @Override
    public byte[] load(String storedFileKey) {
        String key = validateObjectKey(storedFileKey);
        try {
            ResponseBytes<GetObjectResponse> response = s3Client.getObjectAsBytes(
                    GetObjectRequest.builder().bucket(bucket).key(key).build()
            );
            return response.asByteArray();
        } catch (S3Exception ex) {
            if (isMissingObject(ex)) {
                throw new ResourceNotFoundException("Stored file not found");
            }
            throw new BusinessException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "STORAGE_READ_FAILED",
                    "Failed to read stored file"
            );
        } catch (SdkException ex) {
            throw new BusinessException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "STORAGE_READ_FAILED",
                    "Failed to read stored file"
            );
        }
    }

    @Override
    public void delete(String storedFileKey) {
        if (storedFileKey == null || storedFileKey.isBlank()) {
            return;
        }
        String key = validateObjectKey(storedFileKey);
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (SdkException ex) {
            throw new BusinessException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "STORAGE_DELETE_FAILED",
                    "Failed to delete stored file"
            );
        }
    }

    private String createObjectKey(String keyPrefix, String originalFilename) {
        String prefix = sanitizePrefix(keyPrefix);
        String key = (prefix.isEmpty() ? "" : prefix + "/")
                + UUID.randomUUID().toString()
                + safeExtension(originalFilename);
        return validateObjectKey(key);
    }

    private String sanitizePrefix(String keyPrefix) {
        if (keyPrefix == null || keyPrefix.isBlank()) {
            return "";
        }
        String normalized = keyPrefix.replace('\\', '/');
        String[] segments = normalized.split("/", -1);
        return Arrays.stream(segments)
                .filter(segment -> !segment.isBlank())
                .map(segment -> {
                    if (segment.equals(".") || segment.equals("..")) {
                        throw invalidStorageKey();
                    }
                    String safeSegment = segment.replaceAll("[^a-zA-Z0-9_-]", "_");
                    if (safeSegment.isBlank()) {
                        throw invalidStorageKey();
                    }
                    return safeSegment;
                })
                .reduce((left, right) -> left + "/" + right)
                .orElse("");
    }

    private String safeExtension(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "";
        }
        String basename = originalFilename.replace('\\', '/');
        basename = basename.substring(basename.lastIndexOf('/') + 1);
        int dot = basename.lastIndexOf('.');
        if (dot <= 0 || dot == basename.length() - 1) {
            return "";
        }
        String extension = basename.substring(dot + 1).toLowerCase(Locale.ROOT);
        return extension.matches("[a-z0-9]{1,10}") ? "." + extension : "";
    }

    private String validateObjectKey(String key) {
        if (key == null || key.isBlank() || key.startsWith("/") || key.contains("\\")) {
            throw invalidStorageKey();
        }
        String[] segments = key.split("/", -1);
        for (int i = 0; i < segments.length - 1; i++) {
            if (!SAFE_PREFIX_SEGMENT.matcher(segments[i]).matches()) {
                throw invalidStorageKey();
            }
        }
        if (!GENERATED_FILENAME.matcher(segments[segments.length - 1]).matches()) {
            throw invalidStorageKey();
        }
        return key;
    }

    private boolean isMissingObject(S3Exception exception) {
        String errorCode = exception.awsErrorDetails() == null
                ? null
                : exception.awsErrorDetails().errorCode();
        return "NoSuchKey".equals(errorCode)
                || (exception.statusCode() == 404 && (errorCode == null || errorCode.isBlank()));
    }

    private BusinessException invalidStorageKey() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_KEY", "Invalid storage key");
    }
}
