package com.nutrition.controller;

import com.nutrition.entity.NutritionistProfile;
import com.nutrition.entity.Role;
import com.nutrition.entity.User;
import com.nutrition.repository.NutritionistProfileRepository;
import com.nutrition.repository.UserProfileRepository;
import com.nutrition.repository.UserRepository;
import com.nutrition.repository.NutritionistDietPlanRepository;
import com.nutrition.dto.AdminAllocateRequest;
import com.nutrition.dto.AdminResetPasswordRequest;
import com.nutrition.dto.PageResponse;
import com.nutrition.dto.SqlQueryRequest;
import com.nutrition.dto.UserProfileDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.service.UserProfileService;
import com.nutrition.service.SystemSettingService;
import com.nutrition.repository.PasswordResetTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Administrative Command Controller.
 * Provides endpoints for system telemetry, user role management, SQL query console,
 * appointment refunds, and nutritionist licensing audits.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final UserRepository userRepository;
    private final NutritionistProfileRepository nutritionistProfileRepository;
    private final NutritionistDietPlanRepository nutritionistDietPlanRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserProfileService userProfileService;
    private final com.nutrition.repository.DietPlanRepository dietPlanRepository;
    private final com.nutrition.service.AiService aiService;
    private final SystemSettingService systemSettingService;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final com.nutrition.service.WalletService walletService;
    private final com.nutrition.service.NotificationService notificationService;
    private final com.nutrition.repository.AppointmentRepository appointmentRepository;
    private final com.nutrition.repository.ConversationRepository conversationRepository;
    private final com.nutrition.repository.ProgressLogRepository progressLogRepository;
    private final com.nutrition.repository.NotificationRepository notificationRepository;
    private final com.nutrition.repository.WalletRepository walletRepository;
    private final com.nutrition.repository.WalletTransactionRepository walletTransactionRepository;
    private final com.nutrition.repository.TestimonialRepository testimonialRepository;
    private final com.nutrition.repository.VerificationTokenRepository verificationTokenRepository;
    private final com.nutrition.repository.PasswordResetTokenRepository passwordResetTokenRepository;

    @Value("${app.admin.email:}")
    private String configuredAdminEmail;

    @Value("${app.admin.sql-console.enabled:true}")
    private boolean sqlConsoleEnabled;

    private static final Pattern SQL_BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern SQL_LINE_COMMENT = Pattern.compile("--[^\\r\\n]*");
    private static final Pattern SQL_BLOCKED_KEYWORDS = Pattern.compile(
            "\\b(DROP|TRUNCATE|ALTER|GRANT|REVOKE|CREATE|COPY|VACUUM|REINDEX|PG_READ_FILE|PG_LS_DIR|PG_EXECUTE_SERVER_PROGRAM)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SQL_DELETE_OR_UPDATE = Pattern.compile("^\\s*(DELETE|UPDATE)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SQL_HAS_WHERE = Pattern.compile("\\bWHERE\\b", Pattern.CASE_INSENSITIVE);
    private static final Set<String> REDACTED_COLUMNS = Set.of(
            "password_hash", "otp_code", "otp_expiry_date", "token", "reset_token", "verification_token");

    /**
     * Retrieves the current LLM configuration (OpenRouter only).
     */
    @GetMapping("/llm-config")
    public ResponseEntity<Map<String, Object>> getLlmConfig() {
        String effectiveKey = aiService.getEffectiveApiKey();
        boolean hasKey = effectiveKey != null && !effectiveKey.isBlank() && !"mock-key".equals(effectiveKey);
        String maskedKey = "";
        if (hasKey) {
            maskedKey = effectiveKey.length() > 8
                    ? effectiveKey.substring(0, 4) + "..." + effectiveKey.substring(effectiveKey.length() - 4)
                    : "••••••••";
        }

        Map<String, Object> response = new HashMap<>();
        response.put("provider", "OPENROUTER");
        response.put("model", aiService.getEffectiveModel());
        response.put("baseUrl", aiService.getEffectiveBaseUrl());
        response.put("hasApiKey", hasKey);
        response.put("maskedApiKey", maskedKey);
        response.put("defaultModel", "google/gemini-2.5-flash");
        return ResponseEntity.ok(response);
    }

    /**
     * Updates the OpenRouter LLM configuration.
     */
    @PutMapping("/llm-config")
    public ResponseEntity<Map<String, Object>> updateLlmConfig(@RequestBody Map<String, String> body) {
        String model = body.get("model");
        String apiKey = body.get("apiKey");
        String baseUrl = body.get("baseUrl");

        if (model != null && !model.isBlank()) {
            systemSettingService.setSetting("OPENROUTER_MODEL", model.trim());
        }
        if (apiKey != null && !apiKey.isBlank()) {
            systemSettingService.setSetting("OPENROUTER_API_KEY", apiKey.trim());
        }
        if (baseUrl != null) {
            systemSettingService.setSetting("OPENROUTER_BASE_URL", baseUrl.trim());
        }

        return getLlmConfig();
    }

    /**
     * Tests connectivity to OpenRouter with either the saved or candidate configuration.
     */
    @PostMapping("/llm-config/test")
    public ResponseEntity<Map<String, Object>> testLlmConnection(@RequestBody(required = false) Map<String, String> body) {
        String candidateKey = body != null ? body.get("apiKey") : null;
        String candidateModel = body != null ? body.get("model") : null;
        String candidateBaseUrl = body != null ? body.get("baseUrl") : null;

        Map<String, Object> result = aiService.testOpenRouterConnection(candidateKey, candidateModel, candidateBaseUrl);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/credentials")
    public ResponseEntity<Map<String, String>> getAdminCredentials() {
        User adminUser = userRepository.findByRole(Role.ADMIN).stream().findFirst().orElse(null);
        // The ADMIN row is authoritative; config is only a fallback for a
        // database that has not been bootstrapped yet.
        String email = adminUser != null ? adminUser.getEmail() : configuredAdminEmail;
        return ResponseEntity.ok(Map.of(
            "email", email == null ? "" : email,
            "firstName", adminUser != null && adminUser.getFirstName() != null ? adminUser.getFirstName() : "System",
            "lastName", adminUser != null && adminUser.getLastName() != null ? adminUser.getLastName() : "Admin"
        ));
    }

    @PutMapping("/credentials")
    public ResponseEntity<Map<String, String>> updateAdminCredentials(@RequestBody Map<String, String> body) {
        String newEmail = body.get("email");
        String newPassword = body.get("password");
        String newFirstName = body.get("firstName");
        String newLastName = body.get("lastName");

        if (newEmail == null || newEmail.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email cannot be empty"));
        }

        User adminUser = userRepository.findByRole(Role.ADMIN).stream().findFirst().orElse(null);
        if (adminUser == null) {
            adminUser = configuredAdminEmail == null || configuredAdminEmail.isBlank()
                ? null : userRepository.findByEmail(configuredAdminEmail).orElse(null);
        }

        if (adminUser != null) {
            adminUser.setEmail(newEmail);
            if (newFirstName != null) adminUser.setFirstName(newFirstName);
            if (newLastName != null) adminUser.setLastName(newLastName);
            if (newPassword != null && !newPassword.isBlank()) {
                adminUser.setPasswordHash(passwordEncoder.encode(newPassword));
            }
            adminUser.setRole(Role.ADMIN);
            adminUser.setVerified(true);
            userRepository.save(adminUser);
            return ResponseEntity.ok(Map.of(
                "message", "Admin credentials updated successfully!",
                "email", newEmail
            ));
        } else {
            return ResponseEntity.badRequest().body(Map.of("message", "Admin user account not found in database"));
        }
    }

    /**
     * Returns all user profiles (admin view).
     */
    @GetMapping("/all-user-profiles")
    public ResponseEntity<List<UserProfileDto>> getAllUserProfiles() {
        return ResponseEntity.ok(userProfileService.getAllUserProfiles());
    }

    /**
     * Standard single users endpoint. Supports optional {@code role}, {@code page}, and {@code size}.
     * Returns a {@link PageResponse} when pagination params are passed, or the full list otherwise.
     */
    @GetMapping("/users")
    public ResponseEntity<?> getAllUsers(
            @RequestParam(value = "role", required = false) String roleParam,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        Role role = null;
        if (roleParam != null && !roleParam.isBlank()) {
            try {
                role = Role.valueOf(roleParam.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid role filter: " + roleParam);
            }
        }

        if (page != null || size != null) {
            int safePage = Math.max(0, page != null ? page : 0);
            int safeSize = Math.max(1, Math.min(size != null ? size : 20, 100));
            PageRequest pageRequest = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "id"));
            Page<User> resultPage = (role != null)
                    ? userRepository.findByRole(role, pageRequest)
                    : userRepository.findAll(pageRequest);
            return ResponseEntity.ok(PageResponse.from(resultPage));
        }

        List<User> list = (role != null) ? userRepository.findByRole(role) : userRepository.findAll();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/nutritionists")
    public ResponseEntity<List<Map<String, Object>>> getAllNutritionists() {
        // Strictly read-only GET: fetch users whose current role is NUTRITIONIST
        // and batch-load their profiles to avoid N+1 queries and side effects.
        List<User> nutritionistUsers = userRepository.findByRole(Role.NUTRITIONIST);
        List<Long> ids = nutritionistUsers.stream()
                .map(User::getId)
                .filter(java.util.Objects::nonNull)
                .toList();
        Map<Long, NutritionistProfile> profilesByUserId = ids.isEmpty()
                ? Map.of()
                : nutritionistProfileRepository.findByUserIdIn(ids).stream()
                        .filter(p -> p.getUser() != null && p.getUser().getId() != null)
                        .collect(java.util.stream.Collectors.toMap(
                                p -> p.getUser().getId(), p -> p, (a, b) -> a));

        List<Map<String, Object>> resultList = new ArrayList<>();
        for (User u : nutritionistUsers) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", u.getId());
            map.put("userId", u.getId());
            map.put("firstName", u.getFirstName());
            map.put("lastName", u.getLastName());
            map.put("email", u.getEmail());
            map.put("role", u.getRole() != null ? u.getRole().name() : "NUTRITIONIST");
            map.put("verified", false);
            map.put("credentials", "Certified Clinical Nutritionist");
            map.put("specialization", "Clinical & Medical Nutrition");
            map.put("licenseNumber", "RD-" + u.getId() + "84920-IN");
            map.put("approvalStatus", "PENDING");
            map.put("isApproved", false);

            NutritionistProfile profile = profilesByUserId.get(u.getId());
            if (profile != null) {
                if (profile.getCredentials() != null && !profile.getCredentials().isBlank()) {
                    map.put("credentials", profile.getCredentials());
                }
                if (profile.getSpecialization() != null && !profile.getSpecialization().isBlank()) {
                    map.put("specialization", profile.getSpecialization());
                }
                if (profile.getLicenseNumber() != null && !profile.getLicenseNumber().isBlank()) {
                    map.put("licenseNumber", profile.getLicenseNumber());
                }
                String status = profile.getApprovalStatus() != null ? profile.getApprovalStatus() : "PENDING";
                map.put("approvalStatus", status);
                boolean approved = "APPROVED".equalsIgnoreCase(status) || "VERIFIED".equalsIgnoreCase(status);
                map.put("isApproved", approved);
                map.put("verified", approved && u.isVerified());
            }
            resultList.add(map);
        }

        return ResponseEntity.ok(resultList);
    }

    /**
     * Handles request to update user role.
     */
    @PutMapping("/users/{id}/role")
    @Transactional
    public ResponseEntity<User> updateUserRole(@org.springframework.security.core.annotation.AuthenticationPrincipal com.nutrition.security.CustomUserDetails adminDetails, @PathVariable Long id, @RequestBody Map<String, String> body) {
        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
        String requestedRole = body.get("role");
        if (requestedRole == null || requestedRole.isBlank()) {
            throw new IllegalArgumentException("Role cannot be empty");
        }
        Role newRole;
        try {
            newRole = Role.valueOf(requestedRole.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid role: " + requestedRole);
        }
        user.setRole(newRole);
        // Role changes must not invalidate the user's existing OTP verification.
        user.setVerified(true);
        user.setOtpCode(null);
        user.setOtpExpiryDate(null);

        if (newRole == Role.NUTRITIONIST) {
            NutritionistProfile profile = nutritionistProfileRepository.findByUserId(id).orElseGet(() -> {
                NutritionistProfile p = new NutritionistProfile();
                p.setUser(user);
                return p;
            });
            profile.setCredentials("Certified Clinical Nutritionist");
            profile.setSpecialization("Clinical & Medical Nutrition");
            profile.setLicenseNumber("RD-" + user.getId() + "84920-IN");
            profile.setApprovalStatus("PENDING");
            nutritionistProfileRepository.save(profile);
        } else {
            nutritionistProfileRepository.findByUserId(id).ifPresent(nutritionistProfileRepository::delete);
        }

        User savedUser = userRepository.save(user);
        notificationService.notifyUser(savedUser, actorId(adminDetails), "Account Role Updated",
                newRole == Role.NUTRITIONIST
                        ? "Your account is now a Nutritionist account. Complete your nutritionist profile; it will be reviewed before verification."
                        : "Your account role was changed to " + newRole.name().charAt(0) + newRole.name().substring(1).toLowerCase() + " by the NutriMunch team.",
                "SYSTEM", "manage_accounts", newRole == Role.NUTRITIONIST ? "/dashboard/nutritionist/profile" : "/profile");
        return ResponseEntity.ok(savedUser);
    }

    @PostMapping("/users/{id}/reset-password")
    public ResponseEntity<Map<String, String>> resetUserPassword(
            @AuthenticationPrincipal CustomUserDetails adminDetails,
            @PathVariable Long id,
            @Valid @RequestBody AdminResetPasswordRequest body) {
        String newPassword = body.getNewPassword();
        User user = userRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setVerified(true);
        user.setOtpCode(null);
        user.setOtpExpiryDate(null);
        userRepository.save(user);
        notificationService.notifyUser(user, actorId(adminDetails), "Password Changed",
                "Your password was reset by the NutriMunch team. If you did not request this, use \"Forgot Password?\" on the login page to set a new one.",
                "SYSTEM", "lock_reset", "/profile");
        return ResponseEntity.ok(Map.of("message", "Password reset successfully for user " + user.getEmail() + ". Account is verified and enabled."));
    }

    /**
     * Handles request to verify user.
     */
    @PutMapping("/users/{id}/verify")
    public ResponseEntity<User> verifyUser(@PathVariable Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
        user.setVerified(true);
        user.setOtpCode(null);
        user.setOtpExpiryDate(null);
        return ResponseEntity.ok(userRepository.save(user));
    }

    /**
     * Handles request to delete user.
     */
    @DeleteMapping("/users/{id}")
    @Transactional
    public ResponseEntity<Void> deleteUser(
            @AuthenticationPrincipal CustomUserDetails adminDetails,
            @PathVariable Long id) {
        if (adminDetails != null && id.equals(adminDetails.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return ResponseEntity.notFound().build();
        }
        String userEmail = user != null ? user.getEmail() : null;

        // Remove all records owned by or directly linked to the account first.
        conversationRepository.deleteByPatient_IdOrNutritionist_Id(id, id);
        nutritionistDietPlanRepository.deleteReferencingUser(id);
        dietPlanRepository.deleteByUserId(id);
        appointmentRepository.deleteByUserId(id);
        appointmentRepository.deleteByNutritionistId(id);
        progressLogRepository.deleteByUserId(id);
        notificationRepository.deleteByUserIdOrSenderId(id, id);
        walletTransactionRepository.deleteByInitiatorIdOrRecipientId(id, id);
        walletTransactionRepository.deleteBySourceWallet_User_IdOrTargetWallet_User_Id(id, id);
        testimonialRepository.deleteByUserId(id);
        verificationTokenRepository.deleteByUser_Id(id);
        passwordResetTokenRepository.deleteByUser_Id(id);
        walletRepository.deleteByUserId(id);

        nutritionistProfileRepository.findByUserId(id).ifPresent(nutritionistProfileRepository::delete);
        userProfileRepository.findByUserId(id).ifPresent(userProfileRepository::delete);
        userRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/nutritionists/{id}/approve")
    public ResponseEntity<Map<String, Object>> approveNutritionist(
            @AuthenticationPrincipal CustomUserDetails adminDetails,
            @PathVariable Long id) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Nutritionist user not found", "id", id));
        }

        user.setVerified(true);
        userRepository.save(user);

        NutritionistProfile profile = nutritionistProfileRepository.findByUserId(id).orElseGet(() -> {
            NutritionistProfile p = new NutritionistProfile();
            p.setUser(user);
            p.setCredentials("Certified Clinical Nutritionist");
            p.setSpecialization("Clinical & Medical Nutrition");
            p.setLicenseNumber("RD-" + user.getId() + "84920-IN");
            return p;
        });

        profile.setApprovalStatus("APPROVED");
        nutritionistProfileRepository.save(profile);

        notificationService.notifyUser(user, actorId(adminDetails), "Profile Verified",
                "Congratulations! Your nutritionist credentials have been verified. Your profile now shows as verified to clients.",
                "SYSTEM", "verified", "/dashboard/nutritionist/profile");

        return ResponseEntity.ok(Map.of(
            "message", "Nutritionist verified & approved successfully!",
            "id", id,
            "verified", true,
            "approvalStatus", "APPROVED"
        ));
    }

    @PutMapping("/nutritionists/{id}/revoke")
    public ResponseEntity<Map<String, Object>> revokeNutritionist(
            @AuthenticationPrincipal CustomUserDetails adminDetails,
            @PathVariable Long id) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Nutritionist user not found", "id", id));
        }

        user.setVerified(false);
        userRepository.save(user);

        NutritionistProfile profile = nutritionistProfileRepository.findByUserId(id).orElse(null);
        if (profile != null) {
            profile.setApprovalStatus("PENDING");
            nutritionistProfileRepository.save(profile);
        }
        notificationService.notifyUser(user, actorId(adminDetails), "Verification Revoked",
                "Your nutritionist verification was revoked and your profile is back under review. Please check that your credentials and license details are up to date.",
                "SYSTEM", "gpp_maybe", "/dashboard/nutritionist/profile");

        return ResponseEntity.ok(Map.of(
            "message", "Nutritionist verification revoked",
            "id", id,
            "verified", false,
            "approvalStatus", "PENDING"
        ));
    }

    @PostMapping("/settings/otp")
    public ResponseEntity<Map<String, Boolean>> toggleOtp(@RequestBody Map<String, Boolean> body) {
        Boolean enabled = body.get("enabled");
        if (enabled != null) {
            systemSettingService.setOtpEnabled(enabled);
        }
        return ResponseEntity.ok(Map.of("otpEnabled", systemSettingService.isOtpEnabled()));
    }

    @GetMapping("/analytics")
    public ResponseEntity<Map<String, Object>> getAnalytics() {
        BigDecimal totalRevenue = walletTransactionRepository.sumCompletedConsultationRevenue();
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userRepository.count());
        stats.put("totalNutritionists", userRepository.countByRole(Role.NUTRITIONIST));
        stats.put("totalRevenue", totalRevenue != null ? totalRevenue : BigDecimal.ZERO);
        stats.put("totalAppointments", appointmentRepository.count());
        return ResponseEntity.ok(stats);
    }

    @PostMapping("/query")
    public ResponseEntity<Map<String, Object>> executeSqlQuery(
            @AuthenticationPrincipal CustomUserDetails adminDetails,
            @Valid @RequestBody SqlQueryRequest body) {
        if (!sqlConsoleEnabled) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "error", "SQL Console is disabled on this environment."));
        }

        String rawQuery = body.getQuery();
        if (rawQuery == null || rawQuery.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "SQL Query cannot be empty"));
        }

        String stripped = SQL_LINE_COMMENT.matcher(
                SQL_BLOCK_COMMENT.matcher(rawQuery).replaceAll(" ")).replaceAll(" ").trim();
        String withoutTrailingSemi = stripped.replaceAll(";+\\s*$", "").trim();

        if (withoutTrailingSemi.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "SQL Query cannot be empty"));
        }
        if (withoutTrailingSemi.contains(";")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "error", "Multiple stacked SQL statements are not allowed."));
        }
        if (SQL_BLOCKED_KEYWORDS.matcher(withoutTrailingSemi).find()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "error", "Destructive DDL/administrative SQL operations are disabled to protect database integrity."));
        }
        if (SQL_DELETE_OR_UPDATE.matcher(withoutTrailingSemi).find()
                && !SQL_HAS_WHERE.matcher(withoutTrailingSemi).find()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "error", "DELETE/UPDATE statements without a WHERE clause are blocked."));
        }

        log.info("Admin SQL Console executed by userId={}", actorId(adminDetails));

        Map<String, Object> result = new HashMap<>();
        try {
            String upperQuery = withoutTrailingSemi.toUpperCase(Locale.ROOT);
            if (upperQuery.startsWith("SELECT") || upperQuery.startsWith("SHOW")
                    || upperQuery.startsWith("DESCRIBE") || upperQuery.startsWith("EXPLAIN")) {
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(withoutTrailingSemi);
                List<Map<String, Object>> safeRows = sanitizeQueryRows(rows);
                List<String> columns = new ArrayList<>();
                if (!safeRows.isEmpty()) {
                    columns.addAll(safeRows.get(0).keySet());
                }

                result.put("columns", columns);
                result.put("rows", safeRows);
                result.put("rowCount", safeRows.size());
                result.put("success", true);
            } else {
                int affectedRows = jdbcTemplate.update(withoutTrailingSemi);
                result.put("columns", new ArrayList<>());
                result.put("rows", new ArrayList<>());
                result.put("rowCount", affectedRows);
                result.put("success", true);
                result.put("message", "Statement executed successfully. " + affectedRows + " rows affected.");
            }
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.warn("Admin SQL Console error: {}", e.getMessage());
            result.put("success", false);
            result.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(result);
        }
    }

    private static List<Map<String, Object>> sanitizeQueryRows(List<Map<String, Object>> rows) {
        List<Map<String, Object>> safe = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> copy = new LinkedHashMap<>();
            Object keyObj = row.get("setting_key");
            if (keyObj == null) keyObj = row.get("SETTING_KEY");
            String settingKey = keyObj != null ? keyObj.toString().toUpperCase(Locale.ROOT) : "";
            boolean isSecretSetting = settingKey.contains("KEY") || settingKey.contains("SECRET")
                    || settingKey.contains("PASSWORD") || settingKey.contains("TOKEN");

            for (Map.Entry<String, Object> entry : row.entrySet()) {
                String col = entry.getKey() == null ? "" : entry.getKey().toLowerCase(Locale.ROOT);
                if (REDACTED_COLUMNS.contains(col)
                        || (isSecretSetting && "setting_value".equals(col))) {
                    copy.put(entry.getKey(), "[REDACTED]");
                } else {
                    copy.put(entry.getKey(), entry.getValue());
                }
            }
            safe.add(copy);
        }
        return safe;
    }

    /**
     * STEP 2.1: Admin Allocation Endpoint (POST /api/admin/allocate)
     * Admin allocates funds to a User or Nutritionist.
     * Creates a single unique ledger entry of type "admin_allocation", updates recipient's balance, and triggers SSE.
     */
    @PostMapping("/allocate")
    public ResponseEntity<Map<String, Object>> allocateFunds(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody AdminAllocateRequest payload) {
        Long recipientId = payload.resolveRecipientId();
        BigDecimal amount = payload.getAmount();
        String notes = payload.getNotes();

        if (recipientId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "recipientId is required"));
        }

        Long adminId = (userDetails != null && userDetails.getId() != null) ? userDetails.getId() : null;
        return ResponseEntity.ok(walletService.adminAllocate(adminId, recipientId, amount, notes));
    }

    /**
     * Handles request to actor id.
     */
    private static Long actorId(com.nutrition.security.CustomUserDetails details) {
        return details != null ? details.getId() : null;
    }
}
