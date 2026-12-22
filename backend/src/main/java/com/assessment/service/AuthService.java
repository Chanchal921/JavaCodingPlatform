package com.assessment.service;

import com.assessment.entity.AssessmentUser;
import com.assessment.entity.UserSession;
import com.assessment.exception.EmailAlreadyRegisteredException;
import com.assessment.exception.UnauthorizedException;
import com.assessment.repository.AssessmentUserRepository;
import com.assessment.repository.UserSessionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    public static final String SESSION_COOKIE = "CODEASSESS_SESSION";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();
    private final AssessmentUserRepository users;
    private final UserSessionRepository sessions;

    public AuthService(AssessmentUserRepository users, UserSessionRepository sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    @Transactional
    public AuthenticatedSession register(String displayName, String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        if (users.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException();
        }
        AssessmentUser user = users.save(new AssessmentUser(displayName.trim(), normalizedEmail,
                PASSWORD_ENCODER.encode(password)));
        return createSession(user);
    }

    @Transactional
    public AuthenticatedSession login(String email, String password) {
        AssessmentUser user = users.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new UnauthorizedException("Email or password is incorrect"));
        if (!PASSWORD_ENCODER.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("Email or password is incorrect");
        }
        return createSession(user);
    }

    @Transactional(readOnly = true)
    public AssessmentUser requireUser(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("Please log in to continue");
        }
        return sessions.findByTokenHashAndExpiresAtAfter(hashToken(rawToken), Instant.now())
                .map(UserSession::getUser)
                .orElseThrow(() -> new UnauthorizedException("Your session expired. Please log in again"));
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) {
            sessions.deleteById(hashToken(rawToken));
        }
    }

    private AuthenticatedSession createSession(AssessmentUser user) {
        byte[] tokenBytes = new byte[32];
        RANDOM.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant expiresAt = Instant.now().plus(30, ChronoUnit.DAYS);
        sessions.save(new UserSession(hashToken(token), user, expiresAt));
        return new AuthenticatedSession(token, user, expiresAt);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public record AuthenticatedSession(String token, AssessmentUser user, Instant expiresAt) {}
}
