package com.electionvote.controller;

import com.electionvote.dto.WebAuthnFinishRequest;
import com.electionvote.model.Voter;
import com.electionvote.service.VoterAuthenticationService;
import com.electionvote.service.VoterService;
import com.electionvote.service.WebAuthnService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/webauthn")
public class WebAuthnController {

    private static final String PENDING_LOGIN_NATIONAL_ID = "pending_voter_login_national_id";
    private static final String PENDING_LOGIN_CHALLENGE = "pending_voter_login_challenge";
    private static final String PENDING_REGISTRATION_USERNAME = "pending_voter_registration_username";
    private static final String INVALID_LOGIN_MESSAGE =
            "Unable to sign in. Check your voter ID and passkey, then try again.";

    private final WebAuthnService webAuthnService;
    private final VoterService voterService;
    private final VoterAuthenticationService voterAuthenticationService;

    public WebAuthnController(WebAuthnService webAuthnService,
                              VoterService voterService,
                              VoterAuthenticationService voterAuthenticationService) {
        this.webAuthnService = webAuthnService;
        this.voterService = voterService;
        this.voterAuthenticationService = voterAuthenticationService;
    }

    @GetMapping(value = "/register/options", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> getRegisterOptions(HttpSession session) {
        Voter voter = getPendingRegistrationVoter(session);
        if (voter == null || webAuthnService.hasPasskey(voter.getUsername())) {
            return ResponseEntity.status(403).body(Map.of("error", "Passkey setup is only available during registration"));
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(webAuthnService.generateRegistrationOptions(voter, session.getId()));
    }

    @PostMapping("/register/finish")
    public ResponseEntity<?> finishRegistration(@RequestBody WebAuthnFinishRequest request,
                                                 HttpServletRequest servletRequest,
                                                 HttpServletResponse servletResponse,
                                                 HttpSession session) {
        Voter voter = getPendingRegistrationVoter(session);
        if (voter == null || webAuthnService.hasPasskey(voter.getUsername())) {
            return ResponseEntity.status(403).body(Map.of("error", "Passkey setup is only available during registration"));
        }
        if (request == null || request.getChallenge() == null || request.getCredentialJson() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Passkey registration response is incomplete"));
        }
        try {
            webAuthnService.finishRegistration(
                    voter.getUsername(), request.getChallenge(), request.getCredentialJson(), session.getId());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
        session.removeAttribute(PENDING_REGISTRATION_USERNAME);
        voterAuthenticationService.authenticate(voter, servletRequest, servletResponse);
        servletRequest.getSession().setAttribute(
                VoterAuthenticationService.PASSKEY_AUTHENTICATED_SESSION_ATTRIBUTE, true);
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "message", "Passkey registered and verified",
                "redirectUrl", "/elections"));
    }

    @PostMapping(value = "/login/options", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> getVoterLoginOptions(@RequestParam String voterId,
                                                  @AuthenticationPrincipal UserDetails userDetails,
                                                  HttpSession session) {
        clearPendingLogin(session);
        if (userDetails != null) {
            return ResponseEntity.status(409).body(Map.of("error", "Log out before signing in as a voter"));
        }

        String normalizedVoterId;
        try {
            normalizedVoterId = VoterService.normalizeNationalId(voterId);
        } catch (IllegalArgumentException e) {
            return invalidVoterLogin();
        }
        WebAuthnService.AssertionOptions options =
                webAuthnService.generateDiscoverableAssertionOptions(session.getId());
        session.setAttribute(PENDING_LOGIN_NATIONAL_ID, normalizedVoterId);
        session.setAttribute(PENDING_LOGIN_CHALLENGE, options.challenge());
        return ResponseEntity.ok(Map.of(
                "challenge", options.challenge(),
                "optionsJson", options.optionsJson()));
    }

    @PostMapping(value = "/login/finish", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> finishVoterLogin(@RequestBody WebAuthnFinishRequest request,
                                              @AuthenticationPrincipal UserDetails userDetails,
                                              HttpServletRequest servletRequest,
                                              HttpServletResponse servletResponse,
                                              HttpSession session) {
        if (userDetails != null) {
            clearPendingLogin(session);
            return ResponseEntity.status(409).body(Map.of("error", "Log out before signing in as a voter"));
        }
        Object pendingNationalId = session.getAttribute(PENDING_LOGIN_NATIONAL_ID);
        Object pendingChallenge = session.getAttribute(PENDING_LOGIN_CHALLENGE);
        String nationalId = pendingNationalId instanceof String value ? value : null;
        String expectedChallenge = pendingChallenge instanceof String value ? value : null;
        if (request == null || nationalId == null || expectedChallenge == null
                || request.getChallenge() == null || request.getCredentialJson() == null
                || !expectedChallenge.equals(request.getChallenge())) {
            clearPendingLogin(session);
            return invalidVoterLogin();
        }

        String username;
        try {
            username = webAuthnService.verifyDiscoverableAssertion(
                    request.getChallenge(), request.getCredentialJson(), session.getId());
        } catch (IllegalArgumentException e) {
            clearPendingLogin(session);
            return invalidVoterLogin();
        }

        Voter voter = voterService.findByUsername(username)
                .filter(candidate -> "ROLE_VOTER".equals(candidate.getRole()) && candidate.isEnabled())
                .filter(candidate -> matchesNationalId(candidate, nationalId))
                .orElse(null);
        clearPendingLogin(session);
        if (voter == null) {
            return invalidVoterLogin();
        }

        voterAuthenticationService.authenticate(voter, servletRequest, servletResponse);
        servletRequest.getSession().setAttribute(
                VoterAuthenticationService.PASSKEY_AUTHENTICATED_SESSION_ATTRIBUTE, true);
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "redirectUrl", "/elections"));
    }

    @GetMapping(value = "/authenticate/options", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> getAuthenticateOptions(@AuthenticationPrincipal UserDetails userDetails,
                                                     HttpSession session) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Sign in before verifying your passkey"));
        }
        if (!isReadyForBiometricStep(session)) {
            return ResponseEntity.status(403).body(Map.of("error", "Complete voter ID and OTP verification first"));
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(webAuthnService.generateAssertionOptions(userDetails.getUsername(), session.getId()).optionsJson());
    }

    @PostMapping("/authenticate/finish")
    public ResponseEntity<?> finishAuthentication(@AuthenticationPrincipal UserDetails userDetails,
                                                   @RequestBody WebAuthnFinishRequest request,
                                                   HttpSession session) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Sign in before verifying your passkey"));
        }
        if (!isReadyForBiometricStep(session)) {
            return ResponseEntity.status(403).body(Map.of("error", "Complete voter ID and OTP verification first"));
        }
        if (request.getChallenge() == null || request.getCredentialJson() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Passkey verification response is incomplete"));
        }
        webAuthnService.verifyAssertion(
                userDetails.getUsername(), request.getChallenge(), request.getCredentialJson(), session.getId());
        session.setAttribute("biometric_verified_election_id", session.getAttribute("voting_election_id"));
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Passkey verified"));
    }

    private Voter getPendingRegistrationVoter(HttpSession session) {
        Object pendingUsername = session.getAttribute(PENDING_REGISTRATION_USERNAME);
        if (!(pendingUsername instanceof String username)) {
            return null;
        }
        return voterService.findByUsername(username)
                .filter(candidate -> "ROLE_VOTER".equals(candidate.getRole()) && candidate.isEnabled())
                .orElse(null);
    }

    private static void clearPendingLogin(HttpSession session) {
        session.removeAttribute(PENDING_LOGIN_NATIONAL_ID);
        session.removeAttribute(PENDING_LOGIN_CHALLENGE);
    }

    private static boolean matchesNationalId(Voter voter, String normalizedNationalId) {
        try {
            return VoterService.normalizeNationalId(voter.getNationalId()).equals(normalizedNationalId);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static ResponseEntity<Map<String, String>> invalidVoterLogin() {
        return ResponseEntity.status(401).body(Map.of("error", INVALID_LOGIN_MESSAGE));
    }

    private static boolean isReadyForBiometricStep(HttpSession session) {
        return session.getAttribute("voting_election_id") instanceof Long
                && Boolean.TRUE.equals(session.getAttribute("step1_verified"))
                && Boolean.TRUE.equals(session.getAttribute("step2_verified"))
                && Boolean.TRUE.equals(session.getAttribute("step3_verified"));
    }
}
