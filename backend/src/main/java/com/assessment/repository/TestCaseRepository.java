package com.assessment.repository;

import com.assessment.entity.TestCase;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestCaseRepository extends JpaRepository<TestCase, Long> {
    List<TestCase> findByQuestionIdOrderByCaseNumberAsc(Long questionId);
}
