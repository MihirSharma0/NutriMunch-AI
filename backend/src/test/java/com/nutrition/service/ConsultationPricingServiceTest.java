package com.nutrition.service;

import com.nutrition.entity.NutritionistProfile;
import com.nutrition.entity.User;
import com.nutrition.repository.NutritionistProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/** Unit tests for authoritative nutritionist consultation fee parsing and tamper rejection. */
@ExtendWith(MockitoExtension.class)
class ConsultationPricingServiceTest {

    @Mock
    private NutritionistProfileRepository nutritionistProfileRepository;

    @InjectMocks
    private ConsultationPricingService pricingService;

    private static User nutritionist(Long id) {
        User u = new User();
        u.setId(id);
        return u;
    }

    @Test
    void parsesFormattedRupeeFeesAndFallsBackWhenUnset() {
        assertEquals(new BigDecimal("1500.00"), pricingService.parseFee("₹1,500 / Session"));
        assertEquals(new BigDecimal("850.50"), pricingService.parseFee("INR 850.50"));
        assertEquals(new BigDecimal("2000.00"), pricingService.parseFee("Rs. 2,000"));
        assertEquals(null, pricingService.parseFee("Free / TBD"));

        User n = nutritionist(42L);
        when(nutritionistProfileRepository.findByUserId(42L)).thenReturn(Optional.empty());
        assertEquals(new BigDecimal("1500.00"), pricingService.resolveAuthoritativeFee(n));
    }

    @Test
    void rejectsClientSubmittedFeeThatDoesNotMatchNutritionistPrice() {
        User n = nutritionist(42L);
        NutritionistProfile profile = new NutritionistProfile();
        profile.setConsultationFee("₹1,200 / Session");
        when(nutritionistProfileRepository.findByUserId(42L)).thenReturn(Optional.of(profile));

        assertThrows(ResponseStatusException.class,
                () -> pricingService.verifyAndResolveFee(n, new BigDecimal("10.00")));
        assertThrows(ResponseStatusException.class,
                () -> pricingService.verifyAndResolveFee(n, new BigDecimal("0.00")));
    }

    @Test
    void acceptsMatchingFeeOrResolvesServerSideWhenOmitted() {
        User n = nutritionist(42L);
        NutritionistProfile profile = new NutritionistProfile();
        profile.setConsultationFee("₹1,200 / Session");
        when(nutritionistProfileRepository.findByUserId(42L)).thenReturn(Optional.of(profile));

        assertEquals(new BigDecimal("1200.00"), pricingService.verifyAndResolveFee(n, new BigDecimal("1200")));
        assertEquals(new BigDecimal("1200.00"), pricingService.verifyAndResolveFee(n, null));
    }
}
