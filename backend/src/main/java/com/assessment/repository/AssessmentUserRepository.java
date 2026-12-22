package com.assessment.repository;

import com.assessment.entity.AssessmentUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentUserRepository extends JpaRepository<AssessmentUser, Long> {
    Optional<AssessmentUser> findByEmail(String email);
    boolean existsByEmail(String email);
}
