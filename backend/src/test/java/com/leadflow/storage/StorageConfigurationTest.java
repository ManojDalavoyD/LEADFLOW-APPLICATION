package com.leadflow.storage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class StorageConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(StorageConfiguration.class);

    @Test
    void selectsLocalStorageWithoutAwsConfiguration() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(StorageService.class)).isInstanceOf(LocalStorageService.class);
        });
    }

    @Test
    void selectsS3StorageWhenConfigured() {
        contextRunner
                .withPropertyValues(
                        "app.storage.provider=s3",
                        "app.storage.bucket=private-leadflow-test",
                        "app.storage.region=ap-southeast-2"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(StorageService.class)).isInstanceOf(S3StorageService.class);
                });
    }

    @Test
    void failsClearlyForUnsupportedProvider() {
        contextRunner.withPropertyValues("app.storage.provider=azure").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasStackTraceContaining("Unsupported app.storage.provider 'azure'");
        });
    }

    @Test
    void failsClearlyWhenS3BucketIsMissing() {
        contextRunner.withPropertyValues("app.storage.provider=s3").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasStackTraceContaining("app.storage.bucket is required");
        });
    }
}
