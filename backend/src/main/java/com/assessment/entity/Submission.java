package com.assessment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.Instant;

@Entity
@Table(name = "submissions")
public class Submission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private AssessmentUser user;

    @Column(name = "source_code", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String sourceCode;

    @Column(nullable = false, length = 40)
    private String status;

    @Column(name = "total_test_cases", nullable = false)
    private int totalTestCases;

    @Column(name = "passed_test_cases", nullable = false)
    private int passedTestCases;

    @Column(name = "failed_test_cases", nullable = false)
    private int failedTestCases;

    @Column(name = "compilation_status", nullable = false, length = 24)
    private String compilationStatus;

    @Column(name = "execution_status", nullable = false, length = 24)
    private String executionStatus;

    @Column(name = "execution_time_ms", nullable = false)
    private long executionTimeMs;

    @Column(name = "results_json", nullable = false, columnDefinition = "LONGTEXT")
    private String resultsJson;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    protected Submission() {}

    public Submission(AssessmentUser user, Question question, String sourceCode, String status, int totalTestCases,
                      int passedTestCases, int failedTestCases, String compilationStatus,
                      String executionStatus, long executionTimeMs, String resultsJson) {
        this.user = user;
        this.question = question;
        this.sourceCode = sourceCode;
        this.status = status;
        this.totalTestCases = totalTestCases;
        this.passedTestCases = passedTestCases;
        this.failedTestCases = failedTestCases;
        this.compilationStatus = compilationStatus;
        this.executionStatus = executionStatus;
        this.executionTimeMs = executionTimeMs;
        this.resultsJson = resultsJson;
        this.submittedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Question getQuestion() { return question; }
    public AssessmentUser getUser() { return user; }
    public String getSourceCode() { return sourceCode; }
    public String getStatus() { return status; }
    public int getTotalTestCases() { return totalTestCases; }
    public int getPassedTestCases() { return passedTestCases; }
    public int getFailedTestCases() { return failedTestCases; }
    public String getCompilationStatus() { return compilationStatus; }
    public String getExecutionStatus() { return executionStatus; }
    public long getExecutionTimeMs() { return executionTimeMs; }
    public String getResultsJson() { return resultsJson; }
    public Instant getSubmittedAt() { return submittedAt; }
}
