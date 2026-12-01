package com.leadflow.contactimport;

/**
 * Processing lifecycle states for a CSV contact import job.
 */
public enum ImportStatus {
    UPLOADED,
    PROCESSING,
    COMPLETED,
    FAILED
}
