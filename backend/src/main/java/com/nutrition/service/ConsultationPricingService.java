package com.nutrition.service;

import com.nutrition.entity.NutritionistProfile;
import com.nutrition.entity.User;
import com.nutrition.repository.NutritionistProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Single source of truth for resolving and validating a nutritionist's consultation fee.
 * Prevents clients from booking or paying an amount lower than the price set by the nutritionist.
 */
@Service
@RequiredArgsConstructor
public class ConsultationPricingService {

    /** Matches the default displayed by {@code AppointmentService.getAvailableNutritionists()}. */
    public static final BigDecimal DEFAULT_CONSULTATION_FEE = new BigDecimal("1500.00");

    private final NutritionistProfileRepository nutritionistProfileRepository;

    /**
     * Parses a formatted consultation fee string (e.g. {@code "₹1,500 / Session"}) into a positive {@link BigDecimal}.
     */
    public BigDecimal parseFee(String rawFee) {
        if (rawFee == null || rawFee.isBlank()) {
            return null;
        }
        String clean = rawFee.replaceAll("[^0-9.]", "");
        if (clean.isEmpty()) {
            return null;
        }
        // Handle edge cases with multiple dots (e.g. "Rs. 1,500.00")
        int lastDot = clean.lastIndexOf('.');
        int firstDot = clean.indexOf('.');
        if (firstDot != lastDot) {
            clean = clean.replaceAll("\\.", "");
        } else if (firstDot == 0) {
            clean = clean.substring(1);
        }
        if (clean.isEmpty()) {
            return null;
        }
        try {
            BigDecimal parsed = new BigDecimal(clean).setScale(2, RoundingMode.HALF_UP);
            return parsed.compareTo(BigDecimal.ZERO) > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * Resolves the authoritative consultation fee stored on the nutritionist's profile.
     * Falls back to {@link #DEFAULT_CONSULTATION_FEE} only when the nutritionist has not configured a fee yet.
     */
    public BigDecimal resolveAuthoritativeFee(User nutritionist) {
        if (nutritionist == null || nutritionist.getId() == null) {
            return DEFAULT_CONSULTATION_FEE;
        }
        Optional<NutritionistProfile> profileOpt = nutritionistProfileRepository.findByUserId(nutritionist.getId());
        if (profileOpt.isPresent()) {
            BigDecimal configured = parseFee(profileOpt.get().getConsultationFee());
            if (configured != null) {
                return configured;
            }
        }
        return DEFAULT_CONSULTATION_FEE;
    }

    /**
     * Verifies that an optional client-submitted fee matches the nutritionist's authoritative fee.
     * Always returns the server-side authoritative fee.
     */
    public BigDecimal verifyAndResolveFee(User nutritionist, BigDecimal clientSubmittedFee) {
        BigDecimal authoritativeFee = resolveAuthoritativeFee(nutritionist);
        if (clientSubmittedFee != null) {
            if (clientSubmittedFee.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        String.format("Consultation fee must match the nutritionist's fee of ₹%.2f.", authoritativeFee));
            }
            BigDecimal normalizedSubmitted = clientSubmittedFee.setScale(2, RoundingMode.HALF_UP);
            if (normalizedSubmitted.subtract(authoritativeFee).abs().compareTo(new BigDecimal("0.01")) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        String.format("Fee mismatch: this nutritionist charges ₹%.2f per session (received ₹%.2f).",
                                authoritativeFee, normalizedSubmitted));
            }
        }
        return authoritativeFee;
    }
}
