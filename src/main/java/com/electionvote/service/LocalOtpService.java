package com.electionvote.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.security.SecureRandom;
import java.util.Locale;

@Service
public class LocalOtpService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final boolean enabled;
    private final boolean demoProfileActive;

    public LocalOtpService(@Value("${demo.otp-fallback-enabled:false}") boolean enabled,
                           Environment environment) {
        this.demoProfileActive = environment.acceptsProfiles(Profiles.of("demo"))
                && !environment.acceptsProfiles(Profiles.of("prod", "production", "postgres"));
        this.enabled = enabled && demoProfileActive;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isDemoProfileActive() {
        return demoProfileActive;
    }

    public boolean isEnabledForLocalRequest(HttpServletRequest request) {
        if (!enabled || hasProxyHeaders(request)) return false;
        return isLoopbackAddress(request.getRemoteAddr());
    }

    public String generateOtp() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    private static boolean hasProxyHeaders(HttpServletRequest request) {
        return request.getHeader("Forwarded") != null
                || request.getHeader("X-Forwarded-For") != null
                || request.getHeader("X-Forwarded-Host") != null
                || request.getHeader("X-Forwarded-Port") != null
                || request.getHeader("X-Forwarded-Proto") != null
                || request.getHeader("X-Original-Host") != null
                || request.getHeader("X-Real-IP") != null;
    }

    private static boolean isLoopbackAddress(String address) {
        if (address == null || !address.matches("[0-9a-fA-F:.]+")) {
            return false;
        }
        try {
            return InetAddress.getByName(address).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
