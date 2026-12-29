package com.nutrition;

import com.nutrition.config.RateLimitFilter;
import com.nutrition.controller.TestimonialController;
import com.nutrition.entity.Role;
import com.nutrition.entity.Testimonial;
import com.nutrition.entity.User;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.security.CustomUserDetailsService;
import com.nutrition.security.JwtUtils;
import com.nutrition.security.SecurityConfig;
import com.nutrition.service.TestimonialService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP-level privacy, visibility, and response-header checks for testimonials. */
@WebMvcTest(TestimonialController.class)
@Import({SecurityConfig.class, RateLimitFilter.class})
class TestimonialAccessControlTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JwtUtils jwtUtils;
    @MockitoBean private CustomUserDetailsService userDetailsService;
    @MockitoBean private TestimonialService testimonialService;

    private static CustomUserDetails principal(Long id, Role role, String email) {
        User u = new User();
        u.setId(id);
        u.setRole(role);
        u.setEmail(email);
        u.setFirstName("Test");
        u.setLastName("User");
        u.setVerified(true);
        return new CustomUserDetails(u);
    }

    @Test
    void approvedTestimonialsOmitAuthorEmailAndIncludeSecurityHeaders() throws Exception {
        Testimonial approved = new Testimonial();
        approved.setId(1L);
        approved.setUserId(10L);
        approved.setAuthorName("Alice");
        approved.setAuthorEmail("alice@example.com");
        approved.setRating(5);
        approved.setContent("Great app!");
        approved.setStatus("APPROVED");

        when(testimonialService.getApprovedTestimonials()).thenReturn(List.of(approved));

        mockMvc.perform(get("/api/testimonials/approved").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].authorName").value("Alice"))
                .andExpect(jsonPath("$[0].authorEmail").doesNotExist())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void pendingTestimonialIsHiddenFromOtherUsers() throws Exception {
        Testimonial pending = new Testimonial();
        pending.setId(2L);
        pending.setUserId(20L);
        pending.setAuthorName("Bob");
        pending.setAuthorEmail("bob@example.com");
        pending.setRating(4);
        pending.setContent("Pending review");
        pending.setStatus("PENDING");

        when(testimonialService.getTestimonialById(2L)).thenReturn(pending);

        mockMvc.perform(get("/api/testimonials/2").with(user(principal(10L, Role.USER, "alice@example.com"))))
                .andExpect(status().isForbidden());
    }
}
