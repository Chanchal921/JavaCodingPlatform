package com.assessment.repository;

import com.assessment.entity.Submission;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {
    List<Submission> findByUser_IdOrderBySubmittedAtDesc(Long userId);
    Optional<Submission> findByIdAndUser_Id(Long id, Long userId);
}
