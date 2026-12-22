package com.assessment.dto;

import java.util.List;

public record UserProgressResponse(
        int score,
        int maxScore,
        int solvedQuestions,
        int totalQuestions,
        int totalSubmissions,
        List<QuestionProgress> questions) {}
