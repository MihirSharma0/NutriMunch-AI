package com.nutrition.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SqlQueryRequest {
    @NotBlank(message = "SQL Query cannot be empty")
    private String query;
}
