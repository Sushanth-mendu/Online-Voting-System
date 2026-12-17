package com.electionvote.service;

import com.electionvote.model.Voter;
import com.electionvote.repository.VoterRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

    @Mock
    private VoterRepository voterRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private IndianLocationService indianLocationService;

    @InjectMocks
    private VoterService voterService;

    @Test
    void createsBootstrapAdministratorWithEncodedPassword() {
        String email = "admin@example.org";
        String password = "A-secure-bootstrap-password";
        when(voterRepository.findByEmailIgnoreCase(email)).thenReturn(Optional.empty());
        when(voterRepository.existsByUsername(email)).thenReturn(false);
        when(passwordEncoder.encode(password)).thenReturn("encoded-password");
        when(voterRepository.save(any(Voter.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Voter admin = voterService.bootstrapAdmin(email, password);

        assertEquals(email, admin.getEmail());
        assertEquals("ROLE_ADMIN", admin.getRole());
        assertEquals("encoded-password", admin.getPassword());
        verify(voterRepository).save(admin);
    }

    @Test
    void existingBootstrapAdministratorIsNotRecreated() {
        Voter admin = new Voter("admin@example.org", "admin@example.org", "encoded",
                "Administrator", "ADM-001", "ROLE_ADMIN");
        when(voterRepository.findByEmailIgnoreCase("admin@example.org")).thenReturn(Optional.of(admin));

        assertEquals(admin, voterService.bootstrapAdmin("admin@example.org", "A-secure-bootstrap-password"));

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void rejectsShortBootstrapPassword() {
        assertThrows(IllegalArgumentException.class,
                () -> voterService.bootstrapAdmin("admin@example.org", "too-short"));

        verifyNoInteractions(voterRepository, passwordEncoder);
    }
}
