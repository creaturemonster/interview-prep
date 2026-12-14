package com.foodtakeway.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {

    @NotBlank(message = "userEmail is required and must not be blank")
    private String userEmail;

    @NotNull(message = "amount is required")
    @Positive(message = "amount must be positive")
    private Double amount;
}
