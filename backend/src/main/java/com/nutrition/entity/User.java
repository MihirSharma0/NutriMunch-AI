package com.nutrition.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Data
/**
 * Core User Account Entity.
 * Represents platform user credentials, authentication attributes, assigned Role,
 * verification status, and one-time password (OTP) verification codes.
 */
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @JsonIgnore
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "is_verified")
    private boolean isVerified = false;

    @JsonIgnore
    @Column(name = "otp_code")
    private String otpCode;

    @JsonIgnore
    @Column(name = "otp_expiry_date")
    private LocalDateTime otpExpiryDate;

    @Column(name = "password_reset_send_count", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int passwordResetSendCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
