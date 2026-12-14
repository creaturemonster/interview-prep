package com.amigoscode.interview.flight;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Separates client mistakes from infeasible flights (Task 9). Deliberately narrow: there is no
 * catch-all {@code Exception} handler, so genuine server bugs still surface as logged 500s
 * instead of being dressed up as tidy client errors.
 *
 * <ul>
 *   <li>Validation failure → 400 with a JSON body naming every invalid field by its JSON name,
 *       all at once (Task 8).</li>
 *   <li>Unparseable body — malformed JSON, an impossible time such as "25:99", a wrongly typed
 *       value, a missing body → 400 {@link ProblemDetail} (RFC 9457), JSON, no stack trace.</li>
 *   <li>A non-JSON content type is left to Spring's default handling → 415.</li>
 * </ul>
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of(
                        "field", error.getField(),
                        "message", error.getDefaultMessage() == null ? "is invalid" : error.getDefaultMessage()))
                .toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", "Validation failed");
        body.put("errors", errors);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadable(HttpMessageNotReadableException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Malformed request body");
        problem.setDetail("The request body could not be read as a flight plan. "
                + "Check the JSON syntax and that every value has the expected type.");
        return problem;
    }
}
