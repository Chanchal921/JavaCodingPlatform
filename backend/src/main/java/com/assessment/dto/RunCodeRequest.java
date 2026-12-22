package com.assessment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;
import java.nio.charset.StandardCharsets;

public record RunCodeRequest(
        @NotNull @Positive Long questionId,
        @NotBlank @Size(max = 100_000) String sourceCode,
        @Size(max = 16_384) String input) {
    @AssertTrue(message = "sourceCode must be at most 100000 UTF-8 bytes and contain no NUL characters")
    public boolean isSourceCodeTransferable() {
        return sourceCode == null || (sourceCode.indexOf('\0') < 0
                && sourceCode.getBytes(StandardCharsets.UTF_8).length <= 100_000);
    }
}
