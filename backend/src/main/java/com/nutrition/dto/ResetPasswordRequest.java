package com.nutrition.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Data Transfer Object for completing password resets.
 * Carries the reset security token and new account password.
 */
@Data
public class ResetPasswordRequest {
    @NotBlank
    private String token;

    @NotBlank
    @Size(min = 8, max = 40, message = "New password must be between 8 and 40 characters.")
    private String newPassword;
}
