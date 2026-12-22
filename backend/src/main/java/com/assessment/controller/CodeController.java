package com.assessment.controller;

import com.assessment.dto.RunCodeRequest;
import com.assessment.dto.RunCodeResponse;
import com.assessment.dto.SubmitCodeRequest;
import com.assessment.dto.SubmitCodeResponse;
import com.assessment.dto.UserProgressResponse;
import com.assessment.entity.AssessmentUser;
import com.assessment.service.SubmissionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestAttribute;

@RestController
@RequestMapping("/api")
public class CodeController {
    private final SubmissionService submissionService;

    public CodeController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @PostMapping("/code/run")
    public RunCodeResponse run(@Valid @RequestBody RunCodeRequest request) {
        return RunCodeResponse.from(submissionService.run(request.questionId(),
                request.sourceCode(), request.input()));
    }

    @PostMapping("/code/submit")
    public SubmitCodeResponse submit(
            @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AssessmentUser user,
            @Valid @RequestBody SubmitCodeRequest request) {
        return submissionService.submit(user, request);
    }

    @GetMapping("/submissions/{id}")
    public SubmitCodeResponse getSubmission(
            @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AssessmentUser user,
            @PathVariable Long id) {
        return submissionService.getSubmission(user, id);
    }

    @GetMapping("/me/progress")
    public UserProgressResponse progress(
            @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AssessmentUser user) {
        return submissionService.progress(user);
    }
}
