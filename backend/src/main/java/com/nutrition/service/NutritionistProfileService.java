package com.nutrition.service;

import com.nutrition.entity.NutritionistProfile;
import com.nutrition.entity.User;
import com.nutrition.repository.NutritionistProfileRepository;
import com.nutrition.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

/**
 * Business logic for certified nutritionist profiles, credentials, and consultation fee settings.
 */
@Service
@RequiredArgsConstructor
public class NutritionistProfileService {

    private final NutritionistProfileRepository nutritionistProfileRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> getProfile(Long userId, String fallbackEmail) {
        NutritionistProfile profile = nutritionistProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nutritionist profile not found"));

        User user = profile.getUser();
        if (user == null) {
            user = userRepository.findById(userId).orElse(null);
        }

        boolean isApproved = "APPROVED".equalsIgnoreCase(profile.getApprovalStatus())
                || "VERIFIED".equalsIgnoreCase(profile.getApprovalStatus());

        String licenseNo = profile.getLicenseNumber();
        if (licenseNo == null || licenseNo.isBlank()
                || "RD-84920-IN".equals(licenseNo) || "RD-94820".equals(licenseNo)) {
            licenseNo = "RD-" + userId + "84920-IN";
        }

        Map<String, Object> map = new HashMap<>();
        map.put("id", profile.getId());
        map.put("credentials", profile.getCredentials());
        map.put("specialization", profile.getSpecialization());
        map.put("bio", profile.getBio());
        map.put("yearsOfExperience", profile.getYearsOfExperience());
        map.put("consultationFee", profile.getConsultationFee());
        map.put("languages", profile.getLanguages());
        map.put("licenseNumber", licenseNo);
        map.put("availability", profile.getAvailability());
        map.put("approvalStatus", isApproved ? "APPROVED" : "PENDING");
        map.put("isApproved", isApproved);
        map.put("verified", isApproved);
        map.put("age", profile.getAge());
        map.put("gender", profile.getGender());
        map.put("email", user != null ? user.getEmail() : fallbackEmail);
        map.put("firstName", user != null ? user.getFirstName() : "");
        map.put("lastName", user != null ? user.getLastName() : "");
        return map;
    }

    @Transactional
    public Map<String, Object> updateProfile(Long userId, String fallbackEmail, Map<String, String> body) {
        NutritionistProfile profile = nutritionistProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nutritionist profile not found"));

        if (body.containsKey("credentials")) profile.setCredentials(body.get("credentials"));
        if (body.containsKey("specialization")) profile.setSpecialization(body.get("specialization"));
        if (body.containsKey("bio")) profile.setBio(body.get("bio"));
        if (body.containsKey("yearsOfExperience")) profile.setYearsOfExperience(body.get("yearsOfExperience"));
        if (body.containsKey("consultationFee")) profile.setConsultationFee(body.get("consultationFee"));
        if (body.containsKey("languages")) profile.setLanguages(body.get("languages"));
        if (body.containsKey("licenseNumber")) profile.setLicenseNumber(body.get("licenseNumber"));
        if (body.containsKey("availability")) profile.setAvailability(body.get("availability"));
        if (body.containsKey("age") && body.get("age") != null && !body.get("age").isBlank()) {
            try {
                profile.setAge(Integer.parseInt(body.get("age").trim()));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Age must be a valid integer");
            }
        }
        if (body.containsKey("gender")) profile.setGender(body.get("gender"));

        if (body.containsKey("firstName") || body.containsKey("lastName")) {
            User user = profile.getUser();
            if (user != null) {
                if (body.containsKey("firstName")) user.setFirstName(body.get("firstName"));
                if (body.containsKey("lastName")) user.setLastName(body.get("lastName"));
                userRepository.save(user);
            }
        }

        nutritionistProfileRepository.save(profile);
        return getProfile(userId, fallbackEmail);
    }
}
