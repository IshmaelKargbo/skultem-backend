package com.moriba.skultem.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Every endpoint must say who may call it - on the method or its controller. An endpoint with no
// @PreAuthorize is open to ANY signed-in user (and to anyone at all where SecurityConfig permits the
// path), so a new one that forgets the rule fails here rather than shipping open. The few genuinely
// public endpoints are listed below, each with why.
class EndpointAuthorizationCoverageTest {

    private static final Set<String> PUBLIC = Set.of(
            // Sign-in / session flow: there is no signed-in user yet (or it is the user's own session).
            "AuthController#login", "AuthController#systemAdminLogin", "AuthController#refresh",
            "AuthController#tenant", "AuthController#logout",
            // Forgot password: requesting a link (same answer whether or not the account exists; rate-limited),
            // and setting a new password from that link - the token in it is the proof.
            "AuthController#requestPasswordReset", "AuthController#confirmPasswordReset",
            // Marketing site / onboarding, before any account exists.
            "RequestDemoController#create", "SchoolController#create", "SchoolController#count",
            "SystemAdminController#bootstrap",
            // The marketing site's public API (see SecurityConfig): only published content is returned, and
            // the contact form is the one thing it can send. Also the public school directory it reads.
            "PublicMarketingController#testimonials", "PublicMarketingController#posts",
            "PublicMarketingController#post", "PublicMarketingController#contact", "PublicMarketingController#settings",
            "PublicMarketingController#videos", "PublicMarketingController#categories",
            "PublicMarketingController#features",
            "SchoolController#listPublic",
            // Email: the check behind email fields (public forms use it too; rate-limited, says nothing about
            // accounts), and opening a verification link from an email - the token in it is the proof.
            "EmailVerificationController#check", "EmailVerificationController#confirm",
            // Skully, the parents' WhatsApp assistant: no user session - SkullyController checks its shared key
            // (X-Skully-Key) and answers only about the parent whose WhatsApp number the call names.
            "SkullyController#family", "SkullyController#child", "SkullyController#updates",
            "SkullyController#portalAccess", "SkullyController#dueReminders",
            "SkullyController#reminderResult", "SkullyController#optOut",
            // ...and for school staff, only their own school, limited to what their role sees (SkullyStaffService).
            "SkullyController#staffOverview", "SkullyController#staffClasses");

    @Test
    void everyEndpointDeclaresWhoMayCallIt() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

        List<String> open = new ArrayList<>();
        for (var bean : scanner.findCandidateComponents("com.moriba.skultem.infrastructure.rest")) {
            Class<?> controller = Class.forName(bean.getBeanClassName());
            boolean classRule = AnnotatedElementUtils.findMergedAnnotation(controller, PreAuthorize.class) != null;
            for (Method method : controller.getDeclaredMethods()) {
                if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                    continue;
                }
                boolean rule = classRule || AnnotatedElementUtils.findMergedAnnotation(method, PreAuthorize.class) != null;
                String name = controller.getSimpleName() + "#" + method.getName();
                if (!rule && !PUBLIC.contains(name)) {
                    open.add(name);
                }
            }
        }
        assertThat(open).as("endpoints with no @PreAuthorize").isEmpty();
    }
}
