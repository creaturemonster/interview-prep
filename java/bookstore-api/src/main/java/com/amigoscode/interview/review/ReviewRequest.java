package com.amigoscode.interview.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Task 8: incoming review data. There is deliberately no id field, so a client-sent id is ignored. */
public record ReviewRequest(
        @NotBlank(message = "must not be blank") String reviewerName,
        String content,
        @NotNull(message = "must not be null")
        @Min(value = 1, message = "must be at least 1")
        @Max(value = 5, message = "must be at most 5") Integer rating) {
}
