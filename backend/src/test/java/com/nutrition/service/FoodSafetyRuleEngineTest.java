package com.nutrition.service;

import com.nutrition.dto.FoodAnalysisRequestDto;
import com.nutrition.dto.FoodAnalysisResponseDto;
import com.nutrition.repository.RecipeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/** Unit tests for deterministic barcode safety verdicts and AI-vs-record reconciliation. */
@ExtendWith(MockitoExtension.class)
class FoodSafetyRuleEngineTest {

    @Mock
    private RecipeRepository recipeRepository;

    private FoodSafetyRuleEngine engine;

    @BeforeEach
    void setUp() {
        engine = new FoodSafetyRuleEngine(recipeRepository, new OpenFoodFactsClient(new RestTemplate()));
    }

    @Test
    void reconciliationRejectsConflictingCaloriesAndUnsafeVerdicts() {
        Map<String, Object> record = Map.of(
                "product_name", "Cola Drink",
                "nutriments", Map.of("energy-kcal_100g", 200, "sugars_100g", 22.0)
        );

        FoodAnalysisResponseDto conflicting = FoodAnalysisResponseDto.builder()
                .productName("Cola Drink")
                .verdict("CAUTION")
                .nutrition(FoodAnalysisResponseDto.NutritionInfo.builder()
                        .calories(50)
                        .sugarG(22.0)
                        .build())
                .build();
        assertThrows(IllegalStateException.class, () -> engine.reconcileBarcodeAiResult(conflicting, record));

        FoodAnalysisResponseDto unsafeSafe = FoodAnalysisResponseDto.builder()
                .productName("Cola Drink")
                .verdict("SAFE")
                .nutrition(FoodAnalysisResponseDto.NutritionInfo.builder()
                        .calories(200)
                        .sugarG(22.0)
                        .build())
                .build();
        assertThrows(IllegalStateException.class, () -> engine.reconcileBarcodeAiResult(unsafeSafe, record));
    }

    @Test
    void deterministicFallbackFlagsAllergensAsAvoid() {
        when(recipeRepository.findAll()).thenReturn(List.of());

        FoodAnalysisRequestDto req = new FoodAnalysisRequestDto();
        req.setInputType("BARCODE");
        req.setBarcode("8901234567890");

        Map<String, Object> product = Map.of(
                "product_name", "Protein Bar",
                "ingredients_text", "oats, whey protein, honey",
                "nutriments", Map.of("energy-kcal_100g", 210, "sugars_100g", 5.0)
        );

        FoodAnalysisResponseDto result = engine.performRuleBasedAnalysis(req, List.of("Dairy"), product);
        assertEquals("AVOID", result.getVerdict());
        assertEquals(1, result.getMatchedAllergens().size());
    }
}
