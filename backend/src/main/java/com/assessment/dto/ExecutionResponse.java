package com.assessment.dto;

public record ExecutionResponse(
        String compilationStatus,
        String executionStatus,
        String stdout,
        String stderr,
        long executionTimeMs,
        Integer exitCode) {}
