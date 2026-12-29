package com.nutrition.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminAllocateRequest {
    private Long recipientId;
    private Long receiver_id;

    @NotNull(message = "Amount is required.")
    @DecimalMin(value = "0.01", message = "Amount must be positive.")
    private BigDecimal amount;

    private String notes;

    public Long resolveRecipientId() {
        return recipientId != null ? recipientId : receiver_id;
    }
}
