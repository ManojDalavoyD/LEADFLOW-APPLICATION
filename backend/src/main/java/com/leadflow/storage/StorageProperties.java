package com.leadflow.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for {@link StorageService} implementations.
 */
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    private String provider = "local";
    private String localDir = "./storage";

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getLocalDir() {
        return localDir;
    }

    public void setLocalDir(String localDir) {
        this.localDir = localDir;
    }
}
