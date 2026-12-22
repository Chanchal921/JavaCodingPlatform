package com.assessment.dto;

import java.util.List;

public record SubmitCodeResponse(
        Long id,
        String status,
        int totalTestCases,
        int passedTestCases,
        int failedTestCases,
        String compilationStatus,
        String executionStatus,
        long executionTimeMs,
        List<TestCaseResult> results) {}
