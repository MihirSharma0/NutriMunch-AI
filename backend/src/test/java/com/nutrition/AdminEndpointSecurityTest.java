package com.nutrition;

import com.nutrition.config.RateLimitFilter;
import com.nutrition.controller.AdminController;
import com.nutrition.entity.Role;
import com.nutrition.entity.User;
import com.nutrition.repository.*;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.security.CustomUserDetailsService;
import com.nutrition.security.JwtUtils;
import com.nutrition.security.SecurityConfig;
import com.nutrition.service.AiService;
import com.nutrition.service.NotificationService;
import com.nutrition.service.SystemSettingService;
import com.nutrition.service.UserProfileService;
import com.nutrition.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP-level security and contract tests for administrative endpoints. */
@WebMvcTest(AdminController.class)
@Import({SecurityConfig.class, RateLimitFilter.class})
class AdminEndpointSecurityTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JwtUtils jwtUtils;
    @MockitoBean private CustomUserDetailsService userDetailsService;

    @MockitoBean private UserRepository userRepository;
    @MockitoBean private NutritionistProfileRepository nutritionistProfileRepository;
    @MockitoBean private NutritionistDietPlanRepository nutritionistDietPlanRepository;
    @MockitoBean private UserProfileRepository userProfileRepository;
    @MockitoBean private UserProfileService userProfileService;
    @MockitoBean private DietPlanRepository dietPlanRepository;
    @MockitoBean private AiService aiService;
    @MockitoBean private SystemSettingService systemSettingService;
    @MockitoBean private PasswordEncoder passwordEncoder;
    @MockitoBean private JdbcTemplate jdbcTemplate;
    @MockitoBean private WalletService walletService;
    @MockitoBean private NotificationService notificationService;
    @MockitoBean private AppointmentRepository appointmentRepository;
    @MockitoBean private ConversationRepository conversationRepository;
    @MockitoBean private ProgressLogRepository progressLogRepository;
    @MockitoBean private NotificationRepository notificationRepository;
    @MockitoBean private WalletRepository walletRepository;
    @MockitoBean private WalletTransactionRepository walletTransactionRepository;
    @MockitoBean private TestimonialRepository testimonialRepository;
    @MockitoBean private VerificationTokenRepository verificationTokenRepository;
    @MockitoBean private PasswordResetTokenRepository passwordResetTokenRepository;

    private static User buildUser(Long id, Role role, String email) {
        User u = new User();
        u.setId(id);
        u.setRole(role);
        u.setEmail(email);
        u.setFirstName("Test");
        u.setLastName("User");
        u.setPasswordHash("$2a$10$secretHashValue");
        u.setOtpCode("123456");
        u.setOtpExpiryDate(LocalDateTime.now().plusMinutes(10));
        u.setVerified(true);
        return u;
    }

    private static CustomUserDetails adminPrincipal() {
        return new CustomUserDetails(buildUser(1L, Role.ADMIN, "admin@example.com"));
    }

    @Test
    void usersListExcludesPasswordHashAndOtpFields() throws Exception {
        when(userRepository.findAll()).thenReturn(List.of(buildUser(10L, Role.USER, "alice@example.com")));

        mockMvc.perform(get("/api/admin/users").with(user(adminPrincipal())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("alice@example.com"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$[0].otpCode").doesNotExist())
                .andExpect(jsonPath("$[0].otpExpiryDate").doesNotExist());
    }

    @Test
    void approveMissingNutritionistReturnsNotFound() throws Exception {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/admin/nutritionists/999/approve").with(user(adminPrincipal())))
                .andExpect(status().isNotFound());
    }

    @Test
    void sqlConsoleRejectsDestructiveAndStackedQueries() throws Exception {
        CustomUserDetails admin = adminPrincipal();

        mockMvc.perform(post("/api/admin/query")
                        .with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"DROP/**/TABLE users\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post("/api/admin/query")
                        .with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"SELECT 1; DELETE FROM users\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/query")
                        .with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"DELETE FROM users\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sqlConsoleRedactsSecretSettingValues() throws Exception {
        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(
                Map.of("setting_key", "OPENROUTER_API_KEY", "setting_value", "sk-secret-123"),
                Map.of("setting_key", "OTP_ENABLED", "setting_value", "true")
        ));

        mockMvc.perform(post("/api/admin/query")
                        .with(user(adminPrincipal()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"SELECT setting_key, setting_value FROM system_settings\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].setting_value").value("[REDACTED]"))
                .andExpect(jsonPath("$.rows[1].setting_value").value("true"));
    }
}
