package com.electionvote;

import com.electionvote.config.SecurityConfig;
import com.electionvote.controller.AuthController;
import com.electionvote.repository.CandidateRepository;
import com.electionvote.repository.ElectionRepository;
import com.electionvote.repository.VoterRepository;
import com.electionvote.service.VoterService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc
@Import(SecurityConfig.class)
class AdminRegistrationSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VoterRepository voterRepository;

    @MockitoBean
    private ElectionRepository electionRepository;

    @MockitoBean
    private CandidateRepository candidateRepository;

    @MockitoBean
    private VoterService voterService;

    @Test
    void preventsAnonymousAdminRegistration() throws Exception {
        mockMvc.perform(get("/admin/register"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/admin/register")
                        .with(csrf())
                        .param("email", "untrusted@example.org")
                        .param("password", "A-secure-password-that-is-long-enough")
                        .param("confirmPassword", "A-secure-password-that-is-long-enough"))
                .andExpect(status().is3xxRedirection());

        verifyNoInteractions(voterService);
    }

    @Test
    void allowsExistingAdministratorsToOpenRegistrationWithDefaultSecurityHeaders() throws Exception {
        mockMvc.perform(get("/admin/register").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/register"))
                .andExpect(header().string("X-Frame-Options", "DENY"));
    }
}
