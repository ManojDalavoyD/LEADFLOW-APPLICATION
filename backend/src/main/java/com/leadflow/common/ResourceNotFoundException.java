package com.leadflow.common;

import org.springframework.http.HttpStatus;

/**
 * Domain exception thrown when a requested resource does not exist or is out of scope.
 */
public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message);
    }
}
