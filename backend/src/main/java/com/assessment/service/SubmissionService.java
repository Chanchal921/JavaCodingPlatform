package com.assessment.service;

import com.assessment.dto.ExecutionResponse;
import com.assessment.dto.SubmitCodeResponse;
import com.assessment.dto.SubmitCodeRequest;
import com.assessment.dto.TestCaseResult;
import com.assessment.dto.QuestionProgress;
import com.assessment.dto.UserProgressResponse;
import com.assessment.entity.AssessmentUser;
import com.assessment.entity.Question;
import com.assessment.entity.Submission;
import com.assessment.entity.TestCase;
import com.assessment.exception.ResourceNotFoundException;
import com.assessment.repository.SubmissionRepository;
import com.assessment.repository.TestCaseRepository;
import com.assessment.repository.QuestionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubmissionService {
    private static final int REQUIRED_TEST_CASES = 3;
    private final QuestionService questionService;
    private final TestCaseRepository testCases;
    private final SubmissionRepository submissions;
    private final CodeExecutionService codeExecution;
    private final ObjectMapper objectMapper;
    private final QuestionRepository questions;

    public SubmissionService(QuestionService questionService, TestCaseRepository testCases,
                             SubmissionRepository submissions, CodeExecutionService codeExecution,
                             ObjectMapper objectMapper, QuestionRepository questions) {
        this.questionService = questionService;
        this.testCases = testCases;
        this.submissions = submissions;
        this.codeExecution = codeExecution;
        this.objectMapper = objectMapper;
        this.questions = questions;
    }

    public ExecutionResponse run(Long questionId, String sourceCode, String input) {
        Question question = questionService.requireQuestion(questionId);
        return codeExecution.execute(sourceCode, input == null ? question.getSampleInput() : input);
    }

    @Transactional
    public SubmitCodeResponse submit(AssessmentUser user, SubmitCodeRequest request) {
        Question question = questionService.requireQuestion(request.questionId());
        List<TestCase> hiddenCases = testCases.findByQuestionIdOrderByCaseNumberAsc(question.getId());
        if (hiddenCases.size() != REQUIRED_TEST_CASES) {
            throw new IllegalStateException("Question must have exactly three server-side test cases");
        }

        List<TestCaseResult> results = new ArrayList<>(REQUIRED_TEST_CASES);
        int passed = 0;
        long totalExecutionTime = 0;
        String compilationStatus = "SUCCESS";
        String executionStatus = "COMPLETED";
        boolean compilationFailed = false;
        boolean timedOut = false;

        for (TestCase testCase : hiddenCases) {
            if (compilationFailed) {
                results.add(new TestCaseResult(testCase.getCaseNumber(), "COMPILATION_ERROR", "", ""));
                continue;
            }
            ExecutionResponse execution = codeExecution.execute(request.sourceCode(), testCase.getInput());
            totalExecutionTime += Math.max(0, execution.executionTimeMs());
            if ("FAILED".equalsIgnoreCase(execution.compilationStatus())) {
                compilationStatus = "FAILED";
                executionStatus = "NOT_RUN";
                compilationFailed = true;
                results.add(new TestCaseResult(testCase.getCaseNumber(), "COMPILATION_ERROR",
                        safe(execution.stdout()), safe(execution.stderr())));
                continue;
            }

            if ("TIMEOUT".equalsIgnoreCase(execution.executionStatus())) {
                timedOut = true;
                executionStatus = "TIMEOUT";
            }
            boolean successfulExecution = "COMPLETED".equalsIgnoreCase(execution.executionStatus())
                    && (execution.exitCode() == null || execution.exitCode() == 0);
            boolean matched = successfulExecution
                    && normalize(safe(execution.stdout())).equals(normalize(testCase.getExpectedOutput()));
            String resultStatus = matched ? "PASSED"
                    : timedOut && "TIMEOUT".equalsIgnoreCase(execution.executionStatus())
                    ? "TIME_LIMIT_EXCEEDED" : "FAILED";
            if (matched) passed++;
            results.add(new TestCaseResult(testCase.getCaseNumber(), resultStatus,
                    safe(execution.stdout()), safe(execution.stderr())));
        }

        int failed = REQUIRED_TEST_CASES - passed;
        String status = compilationFailed ? "COMPILATION_ERROR"
                : timedOut ? "TIME_LIMIT_EXCEEDED"
                : failed == 0 ? "ACCEPTED" : "WRONG_ANSWER";
        String resultsJson = writeResults(results);
        Submission saved = submissions.save(new Submission(user, question, request.sourceCode(), status,
                REQUIRED_TEST_CASES, passed, failed, compilationStatus, executionStatus,
                totalExecutionTime, resultsJson));
        return response(saved, results);
    }

    @Transactional(readOnly = true)
    public SubmitCodeResponse getSubmission(AssessmentUser user, Long id) {
        Submission submission = submissions.findByIdAndUser_Id(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Submission " + id + " was not found"));
        return response(submission, readResults(submission.getResultsJson()));
    }

    @Transactional(readOnly = true)
    public UserProgressResponse progress(AssessmentUser user) {
        List<Submission> userSubmissions = submissions.findByUser_IdOrderBySubmittedAtDesc(user.getId());
        Map<Long, List<Submission>> submissionsByQuestion = new HashMap<>();
        for (Submission submission : userSubmissions) {
            submissionsByQuestion.computeIfAbsent(submission.getQuestion().getId(), ignored -> new ArrayList<>())
                    .add(submission);
        }
        List<QuestionProgress> progress = questions.findAllByOrderByIdAsc().stream().map(question -> {
            List<Submission> attempts = submissionsByQuestion.getOrDefault(question.getId(), List.of());
            int bestPassed = attempts.stream().mapToInt(Submission::getPassedTestCases).max().orElse(0);
            boolean solved = attempts.stream().anyMatch(attempt -> "ACCEPTED".equals(attempt.getStatus()));
            String latestStatus = attempts.isEmpty() ? null : attempts.get(0).getStatus();
            return new QuestionProgress(question.getId(), question.getTitle(), solved, attempts.size(),
                    bestPassed, latestStatus);
        }).toList();
        int solved = (int) progress.stream().filter(QuestionProgress::solved).count();
        int totalQuestions = progress.size();
        return new UserProgressResponse(totalQuestions == 0 ? 0 : solved * 100 / totalQuestions,
                100, solved, totalQuestions, userSubmissions.size(), progress);
    }

    private SubmitCodeResponse response(Submission submission, List<TestCaseResult> results) {
        return new SubmitCodeResponse(submission.getId(), submission.getStatus(),
                submission.getTotalTestCases(), submission.getPassedTestCases(),
                submission.getFailedTestCases(), submission.getCompilationStatus(),
                submission.getExecutionStatus(), submission.getExecutionTimeMs(), results);
    }

    private String writeResults(List<TestCaseResult> results) {
        try {
            return objectMapper.writeValueAsString(results);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not save submission results", exception);
        }
    }

    private List<TestCaseResult> readResults(String resultsJson) {
        try {
            return objectMapper.readValue(resultsJson, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not read submission results", exception);
        }
    }

    private static String normalize(String value) {
        return value.replace("\r\n", "\n").replace('\r', '\n').strip();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
