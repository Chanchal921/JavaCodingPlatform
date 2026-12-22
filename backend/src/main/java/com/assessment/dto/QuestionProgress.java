package com.assessment.dto;

public record QuestionProgress(
        Long questionId,
        String title,
        boolean solved,
        int attempts,
        int bestPassedTests,
        String latestStatus) {}
