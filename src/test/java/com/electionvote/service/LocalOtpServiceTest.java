package com.electionvote.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalOtpServiceTest {

    @Test
    void enablesLocalOtpOnlyForLocalRequestsInDemoProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("demo");
        LocalOtpService service = new LocalOtpService(true, environment);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("localhost");
        request.setRemoteAddr("127.0.0.1");

        assertTrue(service.isEnabledForLocalRequest(request));

        request.setRemoteAddr("203.0.113.10");
        assertFalse(service.isEnabledForLocalRequest(request));

        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-Host", "public.example");
        assertFalse(service.isEnabledForLocalRequest(request));

        request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-For", "127.0.0.1");
        assertFalse(service.isEnabledForLocalRequest(request));
    }

    @Test
    void disablesLocalOtpOutsideDemoAndInProductionProfiles() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("localhost");
        MockEnvironment productionEnvironment = new MockEnvironment();
        productionEnvironment.setActiveProfiles("demo", "postgres");
        MockEnvironment disabledDemoEnvironment = new MockEnvironment();
        disabledDemoEnvironment.setActiveProfiles("demo");

        assertFalse(new LocalOtpService(true, new MockEnvironment())
                .isEnabledForLocalRequest(request));
        assertFalse(new LocalOtpService(true, productionEnvironment)
                .isEnabledForLocalRequest(request));
        MockEnvironment developmentEnvironment = new MockEnvironment();
        developmentEnvironment.setActiveProfiles("dev");
        assertFalse(new LocalOtpService(true, developmentEnvironment)
                .isEnabledForLocalRequest(request));
        LocalOtpService disabledDemoService = new LocalOtpService(false, disabledDemoEnvironment);
        assertTrue(disabledDemoService.isDemoProfileActive());
        assertFalse(disabledDemoService.isEnabled());
    }
}
