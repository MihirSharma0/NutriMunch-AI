package com.nutrition.controller;

import com.nutrition.entity.Role;
import com.nutrition.entity.Testimonial;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.service.TestimonialService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

/**
 * Client Testimonial Controller.
 *
 * Public visitors may read the approved list. Creating a testimonial requires a
 * signed-in account; the server owns the status and the author id, so a request
 * body can neither approve itself nor pretend to be somebody else. Editing and
 * deleting are limited to the author (or an administrator), and only an
 * administrator may change the visibility status.
 */
@RestController
@RequestMapping("/api/testimonials")
@RequiredArgsConstructor
public class TestimonialController {

    private final TestimonialService testimonialService;

    /** All statuses — moderation view, ADMIN only. */
    @GetMapping
    public ResponseEntity<List<Testimonial>> getAllTestimonials(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        requireAdmin(userDetails);
        return ResponseEntity.ok(testimonialService.getAllTestimonials());
    }

    /** Public marketing page — excludes authorEmail to avoid exposing PII. */
    @GetMapping("/approved")
    public ResponseEntity<List<Testimonial>> getApprovedTestimonials() {
        List<Testimonial> sanitized = testimonialService.getApprovedTestimonials().stream()
                .map(TestimonialController::withoutEmail)
                .toList();
        return ResponseEntity.ok(sanitized);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Testimonial> getTestimonialById(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long id) {
        Testimonial t;
        try {
            t = testimonialService.getTestimonialById(id);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Testimonial not found");
        }
        boolean isApproved = "APPROVED".equalsIgnoreCase(t.getStatus());
        boolean isOwnerOrAdmin = isAdmin(userDetails)
                || (userDetails != null && Objects.equals(t.getUserId(), userDetails.getId()));
        if (!isApproved && !isOwnerOrAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to view this testimonial");
        }
        return ResponseEntity.ok(isOwnerOrAdmin ? t : withoutEmail(t));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Testimonial>> getTestimonialsByUserId(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long userId) {
        if (!isAdmin(userDetails) && !Objects.equals(userId, requireSignedIn(userDetails))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your testimonial list");
        }
        return ResponseEntity.ok(testimonialService.getTestimonialsByUserId(userId));
    }

    @PostMapping
    public ResponseEntity<Testimonial> createTestimonial(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestBody Testimonial testimonial) {
        Long callerId = requireSignedIn(userDetails);
        testimonial.setId(null);
        testimonial.setUserId(callerId);
        testimonial.setStatus("APPROVED");
        return ResponseEntity.ok(testimonialService.createTestimonial(testimonial));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Testimonial> updateTestimonial(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long id,
            @RequestBody Testimonial testimonial) {
        requireOwnerOrAdmin(userDetails, id);
        if (!isAdmin(userDetails)) {
            // Only administrators may change visibility; a user cannot un-hide
            // a testimonial an admin has hidden.
            testimonial.setStatus(null);
        }
        return ResponseEntity.ok(testimonialService.updateTestimonial(id, testimonial));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTestimonial(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long id) {
        requireOwnerOrAdmin(userDetails, id);
        testimonialService.deleteTestimonial(id);
        return ResponseEntity.noContent().build();
    }

    private void requireOwnerOrAdmin(CustomUserDetails userDetails, Long id) {
        Long callerId = requireSignedIn(userDetails);
        if (isAdmin(userDetails)) return;
        Testimonial existing;
        try {
            existing = testimonialService.getTestimonialById(id);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Testimonial not found");
        }
        if (!Objects.equals(existing.getUserId(), callerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your testimonial");
        }
    }

    private Long requireSignedIn(CustomUserDetails userDetails) {
        if (userDetails == null || userDetails.getId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in required");
        }
        return userDetails.getId();
    }

    private void requireAdmin(CustomUserDetails userDetails) {
        if (!isAdmin(userDetails)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin access required");
        }
    }

    private boolean isAdmin(CustomUserDetails userDetails) {
        return userDetails != null && userDetails.getRole() == Role.ADMIN;
    }

    private static Testimonial withoutEmail(Testimonial source) {
        Testimonial copy = new Testimonial();
        copy.setId(source.getId());
        copy.setAuthorName(source.getAuthorName());
        copy.setAuthorEmail(null);
        copy.setAuthorRole(source.getAuthorRole());
        copy.setUserId(source.getUserId());
        copy.setRating(source.getRating());
        copy.setProgramResult(source.getProgramResult());
        copy.setContent(source.getContent());
        copy.setAvatarUrl(source.getAvatarUrl());
        copy.setStatus(source.getStatus());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }
}
