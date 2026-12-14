package com.amigoscode.orderapi;

import com.amigoscode.orderapi.order.IdempotencyConflictException;
import com.amigoscode.orderapi.order.InvalidInputException;
import com.amigoscode.orderapi.order.OrderNotFoundException;
import com.amigoscode.orderapi.order.OrderNotModifiableException;
import com.amigoscode.orderapi.ratelimit.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Story 3: every error leaves as an RFC 9457 {@code ProblemDetail}
 * ({@code application/problem+json}) from this one advice. Extending
 * {@link ResponseEntityExceptionHandler} turns Spring's own errors — malformed JSON,
 * fractional numbers for integer fields, a non-UUID id, a missing parameter — into
 * ProblemDetail bodies too.
 *
 * <p>A 400 for invalid input also carries an {@code errors} object: one entry per invalid
 * field, keyed by its path ({@code items[0].quantity}) or, for a bad query parameter or
 * header, by its name ({@code size}, {@code idempotencyKey}).
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(),
                    error.getDefaultMessage() != null ? error.getDefaultMessage() : "invalid");
        }
        ex.getBindingResult().getGlobalErrors().forEach(error ->
                errors.putIfAbsent(error.getObjectName(),
                        error.getDefaultMessage() != null ? error.getDefaultMessage() : "invalid"));
        return problemWithErrors(HttpStatus.BAD_REQUEST, "Invalid request", errors, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String name = result.getMethodParameter().getParameterName();
            if (name == null) {
                name = "parameter" + result.getMethodParameter().getParameterIndex();
            }
            for (var error : result.getResolvableErrors()) {
                errors.putIfAbsent(name,
                        error.getDefaultMessage() != null ? error.getDefaultMessage() : "invalid");
            }
        });
        return problemWithErrors(HttpStatus.BAD_REQUEST, "Invalid request", errors, headers, request);
    }

    /** Fallback if parameter constraints surface as a ConstraintViolationException instead:
     *  key each violation by the last segment of its property path (the parameter name). */
    @ExceptionHandler(jakarta.validation.ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> constraintViolation(
            jakarta.validation.ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(violation -> {
            String path = violation.getPropertyPath().toString();
            String key = path.substring(path.lastIndexOf('.') + 1);
            errors.putIfAbsent(key, violation.getMessage());
        });
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Invalid request",
                "Validation failed", request);
        problem.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }

    @ExceptionHandler(InvalidInputException.class)
    ResponseEntity<ProblemDetail> invalidInput(InvalidInputException ex, HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Invalid request", ex.getMessage(), request);
        problem.setProperty("errors", ex.errors());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }

    @ExceptionHandler(OrderNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(OrderNotFoundException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem(HttpStatus.NOT_FOUND, "Order not found", ex.getMessage(), request));
    }

    @ExceptionHandler(OrderNotModifiableException.class)
    ResponseEntity<ProblemDetail> conflict(OrderNotModifiableException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem(HttpStatus.CONFLICT, "Order cannot be changed", ex.getMessage(), request));
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ResponseEntity<ProblemDetail> idempotencyConflict(IdempotencyConflictException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Idempotency-Key already used with a different body", ex.getMessage(), request));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    ResponseEntity<ProblemDetail> rateLimited(RateLimitExceededException ex, HttpServletRequest request) {
        // Retry-After is whole seconds, rounded up, so waiting that long is always enough.
        long seconds = ceilSeconds(ex.retryAfter());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, "Too many requests", ex.getMessage(), request));
    }

    private ResponseEntity<Object> problemWithErrors(HttpStatus status, String title,
                                                     Map<String, String> errors,
                                                     HttpHeaders headers, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Validation failed");
        problem.setTitle(title);
        problem.setProperty("errors", errors);
        if (request instanceof ServletWebRequest servletRequest) {
            problem.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
        }
        return handleExceptionInternal(null, problem, headers, status, request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail,
                                         HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        if (request != null) {
            problem.setInstance(URI.create(request.getRequestURI()));
        }
        return problem;
    }

    private static long ceilSeconds(Duration duration) {
        if (duration.isZero() || duration.isNegative()) {
            return 0;
        }
        long seconds = duration.getSeconds();
        return duration.getNano() > 0 ? seconds + 1 : seconds;
    }
}
