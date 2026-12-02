package com.leadflow.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storeLoadAndDeleteFileSuccessfully() {
        StorageProperties props = new StorageProperties();
        props.setLocalDir(tempDir.toString());
        LocalStorageService service = new LocalStorageService(props);

        byte[] payload = "full_name,email\nAsha,asha@example.com\n".getBytes(StandardCharsets.UTF_8);
        String key = service.store("campaigns/42", "contacts.csv", new ByteArrayInputStream(payload));

        assertThat(key).startsWith("campaigns/42/").endsWith("-contacts.csv");
        assertThat(service.load(key)).isEqualTo(payload);

        service.delete(key);
        assertThatThrownBy(() -> service.load(key)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsPathTraversalKeys() {
        StorageProperties props = new StorageProperties();
        props.setLocalDir(tempDir.toString());
        LocalStorageService service = new LocalStorageService(props);

        assertThatThrownBy(() -> service.load("../secret.txt"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("INVALID_STORAGE_KEY"));

        assertThatThrownBy(() -> service.delete("../bad.csv"))
                .isInstanceOf(BusinessException.class);

        service.delete("nonexistent/file.csv");
    }
}
