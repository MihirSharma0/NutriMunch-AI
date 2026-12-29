package com.nutrition.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Data Transfer Object representing a change password request.
 * Carries current password verification and new target password.
 */
@Data
public class ChangePasswordRequest {
    @NotBlank
    private String currentPassword;

    @NotBlank
    @Size(min = 8, max = 40, message = "New password must be between 8 and 40 characters.")
    private String newPassword;
}
