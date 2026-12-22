package com.assessment.controller;

import com.assessment.dto.QuestionResponse;
import com.assessment.service.QuestionService;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/questions")
@Validated
public class QuestionController {
    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping
    public List<QuestionResponse> listQuestions() {
        return questionService.listQuestions();
    }

    @GetMapping("/{id}")
    public QuestionResponse getQuestion(@PathVariable @Positive Long id) {
        return questionService.getQuestion(id);
    }
}
