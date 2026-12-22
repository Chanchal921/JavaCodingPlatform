package com.assessment.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class CodeRequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsValidSourceAndRejectsNulOrOversizedUtf8Source() {
        var valid = new RunCodeRequest(1L, "public class Main {}", null);
        assertTrue(validator.validate(valid).isEmpty());

        var containsNul = new RunCodeRequest(1L, "class Main {" + (char) 0 + "}", null);
        assertFalse(validator.validate(containsNul).isEmpty());

        var oversizedUtf8 = new RunCodeRequest(1L, "😀".repeat(25_001), null);
        assertTrue(validator.validate(oversizedUtf8).stream()
                .anyMatch(error -> error.getPropertyPath().toString().equals("sourceCodeTransferable")));
    }
}
