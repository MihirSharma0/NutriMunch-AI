package com.nutrition.service;

import com.nutrition.dto.FoodAnalysisRequestDto;
import com.nutrition.dto.FoodAnalysisResponseDto;
import com.nutrition.entity.Recipe;
import com.nutrition.repository.RecipeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Deterministic food-safety rule engine and Open Food Facts reconciliation logic.
 * Cross-checks AI outputs against verified barcode records and computes allergen/macro verdicts
 * when the AI service is unavailable or contradicts the source product record.
 */
@Component
@RequiredArgsConstructor
public class FoodSafetyRuleEngine {

    private final RecipeRepository recipeRepository;
    private final OpenFoodFactsClient openFoodFactsClient;

    public boolean hasCompleteVerdict(FoodAnalysisResponseDto result) {
        return result != null
                && result.getProductName() != null && !result.getProductName().isBlank()
                && result.getVerdict() != null && !result.getVerdict().isBlank();
    }

    public boolean matchesBarcodeRecord(FoodAnalysisResponseDto aiResult, Map<String, Object> offProduct) {
        if (offProduct == null)
            return true;
        String source = (openFoodFactsClient.firstNonBlank(offProduct.get("product_name"), offProduct.get("product_name_en"))
                + " " + openFoodFactsClient.firstNonBlank(offProduct.get("brands"))).toLowerCase();
        String aiName = aiResult.getProductName().toLowerCase();
        return Arrays.stream(source.split("[^a-z0-9]+"))
                .filter(word -> word.length() >= 4)
                .anyMatch(aiName::contains);
    }

    public FoodAnalysisResponseDto reconcileBarcodeAiResult(FoodAnalysisResponseDto ai,
                                                            Map<String, Object> offProduct) {
        FoodAnalysisResponseDto.NutritionInfo source = nutritionFromRecord(offProduct);
        FoodAnalysisResponseDto.NutritionInfo reported = ai.getNutrition();
        if (reported == null) {
            throw new IllegalStateException("AI returned no nutrition data for a barcode lookup");
        }
        if (conflicts(source.getCalories(), reported.getCalories())
                || conflicts(source.getSugarG(), reported.getSugarG())
                || conflicts(source.getSodiumMg(), reported.getSodiumMg())) {
            throw new IllegalStateException("AI nutrition values conflict with the product record");
        }
        if ("SAFE".equalsIgnoreCase(ai.getVerdict())
                && ((source.getSugarG() != null && source.getSugarG() >= 18.0)
                        || (source.getSodiumMg() != null && source.getSodiumMg() >= 600.0))) {
            throw new IllegalStateException("AI verdict contradicts the product's sugar or sodium level");
        }
        ai.setNutrition(source);
        ai.setProductFound(true);
        ai.setOutcome("OK");
        return ai;
    }

    private boolean conflicts(Number sourceValue, Number aiValue) {
        return sourceValue != null && aiValue != null
                && Math.abs(sourceValue.doubleValue() - aiValue.doubleValue()) > 1.0;
    }

    public FoodAnalysisResponseDto.NutritionInfo nutritionFromRecord(Map<String, Object> offProduct) {
        Map<?, ?> nutriments = offProduct.get("nutriments") instanceof Map<?, ?> map
                ? map : Collections.emptyMap();
        Double cal = getDoubleOrNullFromMap(nutriments, "energy-kcal_100g", "energy-kcal_serving", "energy-kcal");
        Double pro = getDoubleOrNullFromMap(nutriments, "proteins_100g", "proteins_serving", "proteins");
        Double carb = getDoubleOrNullFromMap(nutriments, "carbohydrates_100g", "carbohydrates_serving", "carbohydrates");
        Double fat = getDoubleOrNullFromMap(nutriments, "fat_100g", "fat_serving", "fat");
        Double fib = getDoubleOrNullFromMap(nutriments, "fiber_100g", "fiber_serving", "fiber");
        Double sug = getDoubleOrNullFromMap(nutriments, "sugars_100g", "sugars_serving", "sugars");
        Double sodium = getDoubleOrNullFromMap(nutriments, "sodium_100g", "sodium_serving", "sodium");
        return FoodAnalysisResponseDto.NutritionInfo.builder()
                .calories(cal == null ? null : cal.intValue())
                .proteinG(pro)
                .carbsG(carb)
                .fatG(fat)
                .fiberG(fib)
                .sugarG(sug)
                .sodiumMg(sodium == null ? null : sodium * 1000.0)
                .micronutrients(Map.of())
                .build();
    }

    public boolean hasNoNutrition(FoodAnalysisResponseDto.NutritionInfo nutrition) {
        return nutrition == null || (nutrition.getCalories() == null && nutrition.getProteinG() == null
                && nutrition.getCarbsG() == null && nutrition.getFatG() == null
                && nutrition.getFiberG() == null && nutrition.getSugarG() == null
                && nutrition.getSodiumMg() == null);
    }

    public FoodAnalysisResponseDto performRuleBasedAnalysis(FoodAnalysisRequestDto request,
                                                            List<String> userAllergies,
                                                            Map<String, Object> offProduct) {
        String inputType = request.getInputType() != null ? request.getInputType().toUpperCase() : "FOOD_IMAGE";
        if (!"BARCODE".equals(inputType)) {
            return issueResponse("AI_UNAVAILABLE",
                    "This image could not be analysed by the vision service. No nutrition data was invented. "
                            + "Try a clearer photo of the food or its label, or use the barcode scanner.");
        }

        String code = openFoodFactsClient.normaliseBarcode(request.getBarcode());
        if (offProduct == null) {
            return issueResponse("NOT_FOUND", openFoodFactsClient.notFoundMessage(code));
        }

        String rawName = openFoodFactsClient.firstNonBlank(offProduct.get("product_name"), offProduct.get("product_name_en"));
        if (rawName == null) {
            return issueResponse("INCOMPLETE_DATA",
                    "The record for barcode " + code + " has no product name, so it cannot be analysed."
                            + " Scan the product's label with image analysis instead.");
        }
        String brands = openFoodFactsClient.firstNonBlank(offProduct.get("brands"));
        String productName = brands != null ? brands + " - " + rawName : rawName;
        String category = openFoodFactsClient.firstNonBlank(offProduct.get("categories"));
        String servingSize = openFoodFactsClient.firstNonBlank(offProduct.get("serving_size"));

        List<String> ingredients = new ArrayList<>();
        String ingText = openFoodFactsClient.firstNonBlank(offProduct.get("ingredients_text_en"),
                offProduct.get("ingredients_text"));
        if (ingText != null) {
            ingredients = Arrays.stream(ingText.split("[,;.]"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty() && s.length() < 80)
                    .collect(Collectors.toList());
        }

        FoodAnalysisResponseDto.NutritionInfo nutrition = nutritionFromRecord(offProduct);
        boolean nutritionIncomplete = hasNoNutrition(nutrition);

        List<FoodAnalysisResponseDto.AdditiveInfo> additives = new ArrayList<>();
        if (offProduct.get("additives_tags") instanceof List<?> addTags) {
            for (Object tag : addTags) {
                String addName = tag.toString().replace("en:", "").toUpperCase();
                additives.add(FoodAnalysisResponseDto.AdditiveInfo.builder()
                        .name(addName)
                        .category("Listed additive")
                        .description("Listed in the product's ingredient registration. "
                                + "No risk assessment is available from the source.")
                        .build());
            }
        }

        List<String> missingData = new ArrayList<>();
        if (nutritionIncomplete) missingData.add("nutrition values");
        if (ingredients.isEmpty()) missingData.add("an ingredient list");

        List<FoodAnalysisResponseDto.AllergenWarning> matchedAllergens = matchAllergens(userAllergies, ingredients);
        Map<String, Boolean> dietSuitability = computeDietSuitability(ingredients, nutrition);

        String verdict;
        StringBuilder explanation = new StringBuilder();
        if (!matchedAllergens.isEmpty()) {
            verdict = "AVOID";
            explanation.append("CRITICAL ALLERGY ALERT: This food contains ");
            explanation.append(matchedAllergens.stream()
                    .map(FoodAnalysisResponseDto.AllergenWarning::getAllergen)
                    .collect(Collectors.joining(", ")));
            explanation.append(" which match your personal profile allergies. Consuming this item presents a health risk.");
        } else if (nutrition.getSugarG() != null && nutrition.getSugarG() >= 18.0) {
            verdict = "CAUTION";
            explanation.append("CAUTION: High sugar level (").append(nutrition.getSugarG())
                    .append("g), exceeding recommended single-serving thresholds.");
            if (!additives.isEmpty()) {
                explanation.append(" Additionally, ").append(additives.size())
                        .append(" synthetic additive(s) were detected.");
            }
        } else if (nutrition.getSodiumMg() != null && nutrition.getSodiumMg() >= 600.0) {
            verdict = "CAUTION";
            explanation.append("CAUTION: High sodium content (").append(nutrition.getSodiumMg())
                    .append("mg) which may impact blood pressure and water retention.");
        } else if (!additives.isEmpty() && additives.stream().anyMatch(a -> "HIGH".equals(a.getRiskLevel()))) {
            verdict = "CAUTION";
            explanation.append("CAUTION: Contains high-risk additives (e.g. ").append(additives.get(0).getName())
                    .append(").");
        } else if (!missingData.isEmpty()) {
            verdict = "CAUTION";
            explanation.append("INCOMPLETE DATA: this product's database record has no ")
                    .append(String.join(" and ", missingData))
                    .append(", so those checks could not be performed. The verdict is cautious because "
                            + "safety cannot be confirmed from the available data.");
        } else {
            verdict = "SAFE";
            explanation.append("SAFE: Clean nutrient profile with no detected user allergy conflicts or elevated health risks. Fits your dietary needs.");
        }

        List<FoodAnalysisResponseDto.AlternativeOption> betterAlternatives =
                ("CAUTION".equals(verdict) || "AVOID".equals(verdict))
                        ? generateBetterAlternatives(userAllergies)
                        : new ArrayList<>();

        return FoodAnalysisResponseDto.builder()
                .productFound(true)
                .outcome("OK")
                .message(missingData.isEmpty() ? null
                        : "This product's database record is missing " + String.join(" and ", missingData)
                                + ". Only the data actually supplied was analysed, so the verdict is provisional.")
                .productName(productName)
                .category(category)
                .servingSize(servingSize)
                .verdict(verdict)
                .verdictExplanation(explanation.toString())
                .ingredientsList(ingredients)
                .matchedAllergens(matchedAllergens)
                .additives(additives)
                .dietSuitability(dietSuitability)
                .nutrition(nutrition)
                .betterAlternatives(betterAlternatives)
                .build();
    }

    public FoodAnalysisResponseDto issueResponse(String outcome, String message) {
        return FoodAnalysisResponseDto.builder()
                .productFound(false)
                .outcome(outcome)
                .message(message)
                .verdict(null)
                .ingredientsList(List.of())
                .matchedAllergens(List.of())
                .additives(List.of())
                .build();
    }

    public Map<String, Object> validateCustomInputByRules(String trimmed) {
        String lower = trimmed.toLowerCase();
        List<String> rejectKeywords = List.of(
                "movie", "movies", "film", "song", "music", "game", "games", "video", "book", "car", "phone",
                "computer", "coding", "travel", "flight", "hotel", "clothing", "shopping", "money", "crypto",
                "stock", "politics", "weapon", "gun", "party", "test", "asdf", "qwerty", "random");
        for (String bad : rejectKeywords) {
            if (lower.matches(".*\\b" + bad + "\\b.*") || lower.contains(bad)) {
                return Map.of("valid", false, "normalized", "", "reason",
                        "Rejected: \"" + trimmed + "\" is not a recognized health goal or dietary restriction.",
                        "category", "INVALID");
            }
        }

        Set<String> goalKeywords = Set.of(
                "weight loss", "weight gain", "muscle", "muscle gain", "fat loss", "healthy eating",
                "balanced nutrition", "high protein", "weight maintenance", "digestion", "digestive",
                "athletic", "performance", "bulking", "cutting", "lean bulk", "endurance", "flexibility",
                "energy", "energy boost", "detox", "cleanse", "anti-aging", "heart health", "cardio",
                "cholesterol", "blood sugar", "insulin", "diabetes", "diabetic", "immunity", "immune",
                "stamina", "strength", "hypertrophy", "tone", "toning", "gut health", "metabolism",
                "metabolic", "longevity", "recovery", "hydration", "sleep", "vitality", "fitness",
                "caloric deficit", "caloric surplus", "maintenance", "macro", "micronutrient");

        Set<String> restrictionKeywords = Set.of(
                "vegan", "vegetarian", "plant-based", "gluten", "gluten-free", "lactose", "lactose-free",
                "dairy", "dairy-free", "keto", "ketogenic", "halal", "kosher", "jain", "paleo", "nut",
                "nuts", "peanut", "peanuts", "tree nut", "shellfish", "crustacean", "egg", "eggs", "soy",
                "wheat", "fish", "sesame", "low sodium", "low salt", "low sugar", "sugar-free", "diabetic",
                "fodmap", "low carb", "nightshade", "histamine", "sulfite", "caffeine-free", "no alcohol",
                "hypoallergenic", "celiac", "allergy", "allergic", "intolerance");

        boolean matchGoal = goalKeywords.stream().anyMatch(lower::contains);
        boolean matchRest = restrictionKeywords.stream().anyMatch(lower::contains);
        if (matchGoal || matchRest) {
            String normalizedCat = matchGoal && matchRest ? "AMBIGUOUS" : (matchGoal ? "GOAL" : "RESTRICTION");
            StringBuilder sb = new StringBuilder();
            for (String w : trimmed.split("\\s+")) {
                if (!w.isBlank()) {
                    sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase()).append(" ");
                }
            }
            return Map.of("valid", true, "normalized", sb.toString().trim(), "reason",
                    "Validated as a nutrition " + normalizedCat.toLowerCase() + ".", "category", normalizedCat);
        }

        return Map.of("valid", false, "normalized", "", "reason",
                "Rejected: \"" + trimmed + "\" does not appear to be a recognized health goal or dietary restriction.",
                "category", "INVALID");
    }

    private List<FoodAnalysisResponseDto.AllergenWarning> matchAllergens(List<String> userAllergies,
                                                                         List<String> ingredients) {
        List<FoodAnalysisResponseDto.AllergenWarning> matched = new ArrayList<>();
        for (String userAllergy : userAllergies) {
            String allergyLower = userAllergy.toLowerCase().trim();
            if (allergyLower.isEmpty()) continue;
            for (String ing : ingredients) {
                String ingLower = ing.toLowerCase();
                if (ingLower.contains(allergyLower)
                        || (allergyLower.contains("dairy") && (ingLower.contains("milk") || ingLower.contains("cheese")
                                || ingLower.contains("whey") || ingLower.contains("feta")))
                        || (allergyLower.contains("nut") && (ingLower.contains("peanut") || ingLower.contains("almond")
                                || ingLower.contains("walnut") || ingLower.contains("cashew")))) {
                    matched.add(FoodAnalysisResponseDto.AllergenWarning.builder()
                            .allergen(userAllergy)
                            .severity("HIGH")
                            .reason("Contains ingredient '" + ing + "' which directly matches your recorded allergy to "
                                    + userAllergy + ".")
                            .build());
                    break;
                }
            }
        }
        return matched;
    }

    private Map<String, Boolean> computeDietSuitability(List<String> ingredients,
                                                        FoodAnalysisResponseDto.NutritionInfo nutrition) {
        Map<String, Boolean> suit = new HashMap<>();
        if (ingredients.isEmpty()) {
            return suit;
        }
        boolean isVegan = ingredients.stream().noneMatch(i -> {
            String l = i.toLowerCase();
            return l.contains("chicken") || l.contains("beef") || l.contains("bacon") || l.contains("milk")
                    || l.contains("cheese") || l.contains("egg") || l.contains("feta") || l.contains("honey")
                    || l.contains("whey");
        });
        boolean isVegetarian = ingredients.stream().noneMatch(i -> {
            String l = i.toLowerCase();
            return l.contains("chicken") || l.contains("beef") || l.contains("bacon") || l.contains("fish")
                    || l.contains("shellfish");
        });
        boolean isGlutenFree = ingredients.stream().noneMatch(i -> {
            String l = i.toLowerCase();
            return l.contains("wheat") || l.contains("barley") || l.contains("rye") || l.contains("gluten");
        });
        suit.put("Vegan", isVegan);
        suit.put("Vegetarian", isVegetarian);
        suit.put("Gluten-Free", isGlutenFree);
        suit.put("Keto", nutrition.getCarbsG() != null && nutrition.getCarbsG() <= 15.0);
        suit.put("Low-Carb", nutrition.getCarbsG() != null && nutrition.getCarbsG() <= 25.0);
        suit.put("Diabetic-Friendly", (nutrition.getSugarG() != null && nutrition.getSugarG() <= 8.0)
                && (nutrition.getFiberG() != null && nutrition.getFiberG() >= 3.0));
        return suit;
    }

    private List<FoodAnalysisResponseDto.AlternativeOption> generateBetterAlternatives(List<String> userAllergies) {
        List<FoodAnalysisResponseDto.AlternativeOption> list = new ArrayList<>();
        for (Recipe r : recipeRepository.findAll()) {
            boolean hasAllergy = false;
            if (r.getIngredients() != null) {
                String ingStr = r.getIngredients().toLowerCase();
                for (String a : userAllergies) {
                    if (!a.isBlank() && ingStr.contains(a.toLowerCase())) {
                        hasAllergy = true;
                        break;
                    }
                }
            }
            if (!hasAllergy) {
                list.add(FoodAnalysisResponseDto.AlternativeOption.builder()
                        .id(r.getId())
                        .title(r.getTitle())
                        .description(r.getDescription())
                        .calories(r.getCalories())
                        .imageUrl(r.getImageUrl())
                        .whyBetter("Nutrient-dense recipe from your internal database free of your flagged allergens.")
                        .build());
            }
            if (list.size() >= 2) break;
        }
        return list;
    }

    private Double getDoubleOrNullFromMap(Map<?, ?> map, String... keys) {
        if (map == null) return null;
        for (String key : keys) {
            if (map.containsKey(key) && map.get(key) != null) {
                try {
                    return Double.valueOf(map.get(key).toString().trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }
}
