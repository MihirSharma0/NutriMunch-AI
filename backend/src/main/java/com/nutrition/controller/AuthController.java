package com.nutrition.controller;

import com.nutrition.dto.ForgotPasswordRequest;
import com.nutrition.dto.JwtResponse;
import com.nutrition.dto.LoginRequest;
import com.nutrition.dto.MessageResponse;
import com.nutrition.dto.RegisterRequest;
import com.nutrition.dto.ResetPasswordRequest;
import com.nutrition.entity.User;
import com.nutrition.repository.UserRepository;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.service.AuthService;
import com.nutrition.dto.GoogleLoginRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Authentication and Identity Controller.
Handles user login, Google OAuth SSO, registration, email verification, OTP confirmation, and password recovery.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;

    @Value("${app.auth.include-debug:false}")
    private boolean includeDebug;

    /**
     * Handles request to authenticate user.
     */
    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        try {
            String jwt = authService.authenticateUser(loginRequest);
            
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

            User user = userRepository.findById(userDetails.getId()).orElseThrow();

            return ResponseEntity.ok(new JwtResponse(jwt,
                    userDetails.getId(),
                    userDetails.getUsername(),
                    user.getFirstName(),
                    user.getLastName(),
                    userDetails.getAuthorities().iterator().next().getAuthority()));
        } catch (AuthService.CredentialException e) {
            // Expected credential outcomes keep their original, actionable text.
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        } catch (Exception e) {
            log.warn("Unexpected login failure ({})", e.getClass().getSimpleName(), e);
            if (includeDebug) {
                String detail = e.getMessage() == null || e.getMessage().isBlank()
                        ? e.getClass().getSimpleName()
                        : e.getMessage();
                return ResponseEntity.badRequest().body(Map.of(
                        "message", AuthService.INVALID_CREDENTIALS_MESSAGE,
                        "debug", detail));
            }
            return ResponseEntity.badRequest().body(new MessageResponse(AuthService.INVALID_CREDENTIALS_MESSAGE));
        }
    }

    /**
     * Handles request to authenticate with google.
     */
    @PostMapping("/google")
    public ResponseEntity<?> authenticateWithGoogle(@Valid @RequestBody GoogleLoginRequest request) {
        try {
            String jwt = authService.authenticateWithGoogle(request);
            
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

            User user = userRepository.findById(userDetails.getId()).orElseThrow();

            return ResponseEntity.ok(new JwtResponse(jwt,
                    userDetails.getId(),
                    userDetails.getUsername(),
                    user.getFirstName(),
                    user.getLastName(),
                    userDetails.getAuthorities().iterator().next().getAuthority()));
        } catch (com.nutrition.exception.RoleRequiredException e) {
            return ResponseEntity.status(428).body(Map.of(
                    "message", "requires_role",
                    "firstName", e.getFirstName(),
                    "lastName", e.getLastName()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
    }

    /**
     * Handles request to register user.
     */
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@Valid @RequestBody RegisterRequest signUpRequest) {
        try {
            authService.registerUser(signUpRequest);
            return ResponseEntity.ok(new MessageResponse("User registered successfully! Please check your email to verify your account."));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
    }

    /**
     * Handles request to verify email.
     */
    @GetMapping("/verify")
    public ResponseEntity<?> verifyEmail(@RequestParam("token") String token) {
        boolean isVerified = authService.verifyEmail(token);
        if (isVerified) {
            return ResponseEntity.ok(new MessageResponse("Email verified successfully!"));
        } else {
            return ResponseEntity.badRequest().body(new MessageResponse("Invalid or expired verification token."));
        }
    }

    /**
     * Handles request to forgot password.
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        try {
            authService.requestPasswordReset(request.getEmail());
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage()));
        }
        return ResponseEntity.ok(new MessageResponse("A password reset link has been sent to your registered email."));
    }

    /**
     * Handles request to reset password.
     */
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        boolean isReset = authService.resetPassword(request.getToken(), request.getNewPassword());
        if (isReset) {
            return ResponseEntity.ok(new MessageResponse("Password reset successfully!"));
        } else {
            return ResponseEntity.badRequest().body(new MessageResponse("Invalid or expired reset token."));
        }
    }

    /**
     * Handles request to verify otp.
     */
    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@Valid @RequestBody com.nutrition.dto.OtpVerificationRequest request) {
        com.nutrition.dto.AuthResponse response = authService.verifyOtp(request.getEmail(), request.getOtp());
        if (response != null) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.badRequest().body(new MessageResponse("Invalid or expired OTP."));
        }
    }

    /**
     * Handles request to resend otp.
     */
    @PostMapping("/resend-otp")
    public ResponseEntity<?> resendOtp(@RequestParam("email") String email) {
        try {
            authService.resendOtp(email);
            return ResponseEntity.ok(new MessageResponse("If your account exists and is unverified, a new OTP has been sent to your email."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(new MessageResponse("Failed to resend OTP."));
        }
    }

    /**
     * Handles request to change password.
     */
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody com.nutrition.dto.ChangePasswordRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).body(new MessageResponse("Unauthorized"));
        }
        
        Object principal = authentication.getPrincipal();
        if (!(principal instanceof CustomUserDetails)) {
            return ResponseEntity.status(401).body(new MessageResponse("Unauthorized"));
        }
        
        CustomUserDetails userDetails = (CustomUserDetails) principal;
        boolean isChanged = authService.changePassword(userDetails.getId(), request.getCurrentPassword(), request.getNewPassword());
        if (isChanged) {
            return ResponseEntity.ok(new MessageResponse("Password changed successfully!"));
        } else {
            return ResponseEntity.badRequest().body(new MessageResponse("Invalid current password."));
        }
    }
}
