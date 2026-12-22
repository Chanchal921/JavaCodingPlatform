package com.assessment.dto;

public record TestCaseResult(
        int testCaseNumber,
        String status,
        String stdout,
        String stderr) {}
