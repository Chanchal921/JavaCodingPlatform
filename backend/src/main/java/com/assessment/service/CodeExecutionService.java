package com.assessment.service;

import com.assessment.dto.ExecutionRequest;
import com.assessment.dto.ExecutionResponse;
import com.assessment.exception.ExecutionServiceException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class CodeExecutionService {
    private final RestClient restClient;

    public CodeExecutionService(RestClient executionRestClient) {
        this.restClient = executionRestClient;
    }

    public ExecutionResponse execute(String sourceCode, String input) {
        try {
            ExecutionResponse response = restClient.post()
                    .uri("/execute")
                    .body(new ExecutionRequest(sourceCode, input))
                    .retrieve()
                    .body(ExecutionResponse.class);
            if (response == null) {
                throw new ExecutionServiceException("Execution service returned an empty response");
            }
            return response;
        } catch (RestClientException exception) {
            throw new ExecutionServiceException("Execution service is unavailable", exception);
        }
    }
}
