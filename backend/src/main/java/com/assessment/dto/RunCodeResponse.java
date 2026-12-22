package com.assessment.dto;

public record RunCodeResponse(
        String compilationStatus,
        String executionStatus,
        String stdout,
        String stderr,
        long executionTimeMs,
        Integer exitCode) {
    public static RunCodeResponse from(ExecutionResponse result) {
        return new RunCodeResponse(result.compilationStatus(), result.executionStatus(),
                result.stdout(), result.stderr(), result.executionTimeMs(), result.exitCode());
    }
}
