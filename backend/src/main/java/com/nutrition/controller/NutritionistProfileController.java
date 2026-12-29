package com.nutrition.controller;

import com.nutrition.security.CustomUserDetails;
import com.nutrition.service.NutritionistProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Certified Nutritionist Profile Controller.
 * Delegates credential, bio, and consultation-fee management to {@link NutritionistProfileService}.
 */
@RestController
@RequestMapping("/api/nutritionist/profile")
@RequiredArgsConstructor
public class NutritionistProfileController {

    private final NutritionistProfileService nutritionistProfileService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getProfile(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(nutritionistProfileService.getProfile(userDetails.getId(), userDetails.getUsername()));
    }

    @PutMapping
    public ResponseEntity<Map<String, Object>> updateProfile(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(nutritionistProfileService.updateProfile(
                userDetails.getId(), userDetails.getUsername(), body));
    }
}
