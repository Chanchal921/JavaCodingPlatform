package com.assessment.service;

import com.assessment.dto.QuestionResponse;
import com.assessment.entity.Question;
import com.assessment.exception.ResourceNotFoundException;
import com.assessment.repository.QuestionRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;

@Service
@Transactional(readOnly = true)
public class QuestionService {
    private final QuestionRepository questions;

    public QuestionService(QuestionRepository questions) {
        this.questions = questions;
    }

    public List<QuestionResponse> listQuestions() {
        return questions.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(QuestionResponse::from).toList();
    }

    public QuestionResponse getQuestion(Long id) {
        return QuestionResponse.from(requireQuestion(id));
    }

    public Question requireQuestion(Long id) {
        return questions.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Question " + id + " was not found"));
    }
}
