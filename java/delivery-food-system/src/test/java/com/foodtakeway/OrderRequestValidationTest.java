package com.foodtakeway;

import com.foodtakeway.dto.OrderRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class OrderRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void blankEmailAndMissingAmountAreNamed() {
        Set<String> fields = validator.validate(new OrderRequest("   ", null)).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
        assertThat(fields).contains("userEmail", "amount");
    }

    @Test
    void negativeAmountIsRejected() {
        Set<ConstraintViolation<OrderRequest>> violations =
                validator.validate(new OrderRequest("a@b.com", -5.0));
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("amount"));
    }

    @Test
    void validRequestPasses() {
        assertThat(validator.validate(new OrderRequest("a@b.com", 12.5))).isEmpty();
    }
}
