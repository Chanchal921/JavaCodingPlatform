package com.assessment.repository;

import com.assessment.entity.UserSession;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSessionRepository extends JpaRepository<UserSession, String> {
    @EntityGraph(attributePaths = "user")
    Optional<UserSession> findByTokenHashAndExpiresAtAfter(String tokenHash, Instant now);
}
