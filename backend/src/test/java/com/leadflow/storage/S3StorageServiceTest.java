package com.leadflow.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

class S3StorageServiceTest {

    private S3Client s3Client;
    private S3StorageService service;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties();
        properties.setBucket("private-leadflow-test");
        s3Client = mock(S3Client.class);
        service = new S3StorageService(properties, s3Client);
    }

    @Test
    void storesWithGeneratedSafeKeyAndPreservesExtension() {
        byte[] payload = "full_name,email\nAsha,asha@example.com\n".getBytes(StandardCharsets.UTF_8);

        String key = service.store(
                "campaigns/42",
                "..\\unsafe path\\contacts.CSV",
                new ByteArrayInputStream(payload)
        );

        assertThat(key).matches("campaigns/42/[0-9a-f-]{36}\\.csv");
        verify(s3Client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void downloadsObjectBytes() {
        byte[] payload = "report".getBytes(StandardCharsets.UTF_8);
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), payload));

        assertThat(service.load("campaigns/42/7d444840-9dc0-11d1-b245-5ffdce74fad2.csv"))
                .isEqualTo(payload);
    }

    @Test
    void mapsMissingObjectToNotFound() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(404).build());

        assertThatThrownBy(() -> service.load("campaigns/42/7d444840-9dc0-11d1-b245-5ffdce74fad2.csv"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deletesObjectAndIgnoresBlankKey() {
        service.delete("campaigns/42/7d444840-9dc0-11d1-b245-5ffdce74fad2.csv");
        service.delete(" ");

        verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void rejectsTraversalAndNonGeneratedObjectKeys() {
        assertThatThrownBy(() -> service.store("../private", "contacts.csv", new ByteArrayInputStream(new byte[0])))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.load("../private.csv"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.delete("campaigns/42/../../private.csv"))
                .isInstanceOf(BusinessException.class);
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void mapsS3FailuresToStorageErrorWithoutProviderDetails() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(403).message("sensitive provider response").build());

        assertThatThrownBy(() -> service.load("campaigns/42/7d444840-9dc0-11d1-b245-5ffdce74fad2.csv"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Failed to read stored file")
                .hasNoCause();
    }
}
