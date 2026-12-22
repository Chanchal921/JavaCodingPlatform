package com.assessment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.assessment.entity.AssessmentUser;
import com.assessment.entity.UserSession;
import com.assessment.repository.AssessmentUserRepository;
import com.assessment.repository.UserSessionRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private AssessmentUserRepository users;
    @Mock
    private UserSessionRepository sessions;

    @Test
    void registrationStoresHashedPasswordAndCreatesAnOpaqueSession() {
        when(users.existsByEmail("alex@example.com")).thenReturn(false);
        when(users.save(any(AssessmentUser.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(sessions.save(any(UserSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        AuthService service = new AuthService(users, sessions);

        AuthService.AuthenticatedSession authenticated =
                service.register(" Alex Morgan ", "Alex@Example.com", "a-long-password");

        ArgumentCaptor<AssessmentUser> userCaptor = ArgumentCaptor.forClass(AssessmentUser.class);
        verify(users).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("alex@example.com");
        assertThat(userCaptor.getValue().getDisplayName()).isEqualTo("Alex Morgan");
        assertThat(new BCryptPasswordEncoder().matches("a-long-password",
                userCaptor.getValue().getPasswordHash())).isTrue();
        assertThat(authenticated.token()).isNotBlank();
        verify(sessions).save(any(UserSession.class));
    }

    @Test
    void loginMatchesTheStoredPasswordHash() {
        String passwordHash = new BCryptPasswordEncoder().encode("correct-password");
        AssessmentUser user = new AssessmentUser("Alex", "alex@example.com", passwordHash);
        when(users.findByEmail("alex@example.com")).thenReturn(Optional.of(user));
        when(sessions.save(any(UserSession.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthService.AuthenticatedSession authenticated =
                new AuthService(users, sessions).login("ALEX@example.com", "correct-password");

        assertThat(authenticated.user()).isSameAs(user);
        assertThat(authenticated.expiresAt()).isAfter(java.time.Instant.now());
    }
}
