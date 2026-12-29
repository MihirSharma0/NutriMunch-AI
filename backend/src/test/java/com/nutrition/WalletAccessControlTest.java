package com.nutrition;

import com.nutrition.config.RateLimitFilter;
import com.nutrition.controller.WalletController;
import com.nutrition.entity.Role;
import com.nutrition.entity.User;
import com.nutrition.repository.UserRepository;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.security.CustomUserDetailsService;
import com.nutrition.security.JwtUtils;
import com.nutrition.security.SecurityConfig;
import com.nutrition.service.WalletService;
import com.nutrition.service.WalletSseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP-level access-control tests for wallet balance and stream token handling. */
@WebMvcTest(WalletController.class)
@Import({SecurityConfig.class, RateLimitFilter.class})
class WalletAccessControlTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JwtUtils jwtUtils;
    @MockitoBean private CustomUserDetailsService userDetailsService;
    @MockitoBean private WalletService walletService;
    @MockitoBean private WalletSseService walletSseService;
    @MockitoBean private UserRepository userRepository;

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
    void walletLookupRejectsAnotherUsersIdentifiersForNonAdmin() throws Exception {
        CustomUserDetails alice = principal(10L, Role.USER, "alice@example.com");

        mockMvc.perform(get("/api/wallet/me").param("userId", "20").with(user(alice)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/wallet/me").param("email", "bob@example.com").with(user(alice)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/wallet/me").header("X-User-Email", "bob@example.com").with(user(alice)))
                .andExpect(status().isForbidden());

        verify(walletService, never()).getWalletInfo(anyLong());
    }

    @Test
    void walletLookupAllowsOwnBalanceAndAdminInspection() throws Exception {
        CustomUserDetails alice = principal(10L, Role.USER, "alice@example.com");
        CustomUserDetails admin = principal(1L, Role.ADMIN, "admin@example.com");

        when(walletService.getWalletInfo(10L)).thenReturn(Map.of("balance", new BigDecimal("500.00"), "currency", "INR"));
        when(walletService.getWalletInfo(20L)).thenReturn(Map.of("balance", new BigDecimal("900.00"), "currency", "INR"));

        mockMvc.perform(get("/api/wallet/me").with(user(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500.00));

        mockMvc.perform(get("/api/wallet/me").param("userId", "20").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(900.00));
    }

    @Test
    void queryParamTokenIsRejectedOnWalletBalanceEndpoint() throws Exception {
        when(jwtUtils.validateJwtToken("fake-jwt")).thenReturn(true);
        when(jwtUtils.getUserIdFromJwtToken("fake-jwt")).thenReturn(10L);
        when(jwtUtils.getUserNameFromJwtToken("fake-jwt")).thenReturn("alice@example.com");

        mockMvc.perform(get("/api/wallet/me").param("token", "fake-jwt").with(anonymous()))
                .andExpect(status().isUnauthorized());

        verify(userDetailsService, never()).loadUserByTokenIdentity(any(), any());
    }
}
