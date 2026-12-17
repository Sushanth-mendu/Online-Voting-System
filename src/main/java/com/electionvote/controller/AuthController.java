package com.electionvote.controller;

import com.electionvote.dto.AdminRegistrationRequest;
import com.electionvote.dto.RegistrationRequest;
import com.electionvote.model.Voter;
import com.electionvote.service.VoterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final VoterService voterService;

    public AuthController(VoterService voterService) {
        this.voterService = voterService;
    }

    @GetMapping("/login")
    public String login(@RequestParam(value = "error", required = false) String error,
                        @RequestParam(value = "logout", required = false) String logout,
                        @RequestParam(value = "registered", required = false) String registered,
                        Model model) {
        if (error != null) {
            model.addAttribute("errorMessage", "Invalid username or password.");
        }
        if (logout != null) {
            model.addAttribute("successMessage", "You have been logged out successfully.");
        }
        if (registered != null) {
            model.addAttribute("successMessage", "admin".equals(registered)
                    ? "Administrator account created. Log in with your email and password."
                    : "Voter account created. Complete passkey setup, then sign in with your voter ID and passkey.");
        }
        model.addAttribute("adminLoginOpen", error != null || registered != null);
        return "index";
    }

    // Voter Registration
    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("registrationRequest", new RegistrationRequest());
        return "register";
    }

    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public String registerVoter(@ModelAttribute RegistrationRequest registrationRequest,
                                HttpServletRequest request,
                                Model model) {
        Voter voter;
        try {
            voter = voterService.registerVoter(registrationRequest);
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("registrationRequest", registrationRequest);
            return "register";
        } catch (IllegalStateException e) {
            model.addAttribute("errorMessage", "We could not create the demo account. Please try again.");
            model.addAttribute("registrationRequest", registrationRequest);
            return "register";
        }
        request.getSession(true);
        request.changeSessionId();
        request.getSession().setAttribute("pending_voter_registration_username", voter.getUsername());
        return "redirect:/register/passkey";
    }

    @GetMapping("/register/passkey")
    public String registerPasskeyPage(HttpSession session) {
        if (!(session.getAttribute("pending_voter_registration_username") instanceof String)) {
            return "redirect:/login";
        }
        return "register-passkey";
    }

    // Admin Registration
    @GetMapping("/admin/register")
    public String adminRegisterForm(Model model) {
        model.addAttribute("adminRegistrationRequest", new AdminRegistrationRequest());
        return "admin/register";
    }

    @PostMapping("/admin/register")
    public String registerAdmin(@ModelAttribute AdminRegistrationRequest request,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        model.addAttribute("adminRegistrationRequest", request);
        if (request.getPassword() == null || request.getPassword().isBlank()) {
            model.addAttribute("errorMessage", "Enter a password.");
            return "admin/register";
        }
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            model.addAttribute("errorMessage", "The passwords do not match. Re-enter them and try again.");
            return "admin/register";
        }
        try {
            voterService.registerAdmin(request);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Administrator account created. Log in with your email and password.");
            return "redirect:/login?registered=admin";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "admin/register";
        }
    }
}
