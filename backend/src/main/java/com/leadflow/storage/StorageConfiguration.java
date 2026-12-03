package com.leadflow.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfiguration {

    @Bean
    @ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
    StorageService localStorageService(StorageProperties properties) {
        return new LocalStorageService(properties);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3")
    S3Client s3Client(StorageProperties properties) {
        if (properties.getBucket() == null || properties.getBucket().isBlank()) {
            throw new IllegalStateException("app.storage.bucket is required when app.storage.provider=s3");
        }
        if (properties.getRegion() == null || properties.getRegion().isBlank()) {
            throw new IllegalStateException("app.storage.region is required when app.storage.provider=s3");
        }
        return S3Client.builder()
                .region(Region.of(properties.getRegion()))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3")
    StorageService s3StorageService(StorageProperties properties, S3Client s3Client) {
        return new S3StorageService(properties, s3Client);
    }

    @Bean
    @ConditionalOnMissingBean(StorageService.class)
    StorageService unsupportedStorageProvider(StorageProperties properties) {
        throw new IllegalStateException(
                "Unsupported app.storage.provider '" + properties.getProvider() + "'; expected 'local' or 's3'"
        );
    }
}
