package com.assessment.dto;

import com.assessment.entity.AssessmentUser;

public record UserResponse(Long id, String displayName, String email) {
    public static UserResponse from(AssessmentUser user) {
        return new UserResponse(user.getId(), user.getDisplayName(), user.getEmail());
    }
}
