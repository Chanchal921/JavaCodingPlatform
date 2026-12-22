package com.assessment.dto;

import com.assessment.entity.Question;

public record QuestionResponse(
        Long id,
        String title,
        String description,
        String difficulty,
        String inputFormat,
        String outputFormat,
        String constraints,
        String starterCode,
        String sampleInput,
        String sampleOutput) {
    public static QuestionResponse from(Question question) {
        return new QuestionResponse(question.getId(), question.getTitle(), question.getDescription(),
                question.getDifficulty(), question.getInputFormat(), question.getOutputFormat(),
                question.getConstraints(), question.getStarterCode(), question.getSampleInput(),
                question.getSampleOutput());
    }
}
