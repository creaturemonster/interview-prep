package com.amigoscode.orderapi.order;

import com.amigoscode.orderapi.ratelimit.RateLimiter;
import com.amigoscode.orderapi.ratelimit.RateLimitExceededException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

/**
 * The HTTP contract.
 *
 * <p>Story 2 choice: cancel is {@code POST /orders/{id}/cancel}, not DELETE — a cancelled
 * order still exists for the customer, support and the restaurant, so cancelling is an
 * action on the order, not a deletion. Cancelling an already cancelled order answers
 * {@code 200} with the same order, unchanged.
 *
 * <p>Story 4 choices: a replay answers {@code 201} with the original order and the same
 * {@code Location}, so a retrying client needs no special case; the same key with a
 * different body answers {@code 422}.
 */
@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orders;
    private final RateLimiter rateLimiter;

    public OrderController(OrderService orders, RateLimiter rateLimiter) {
        this.orders = orders;
        this.rateLimiter = rateLimiter;
    }

    /** Story 1: 201 Created, a Location header and the order. Story 4 adds the header, story 5 the limit. */
    @PostMapping
    public ResponseEntity<Order> create(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        validateIdempotencyKey(idempotencyKey);
        // Story 5: one token per POST, per customer. Reads are not limited, and a
        // rejected request creates no order.
        RateLimiter.Decision decision = rateLimiter.tryAcquire(request.customerId());
        if (!decision.allowed()) {
            throw new RateLimitExceededException(decision.retryAfter());
        }
        Placement placement = orders.place(request, idempotencyKey);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}").buildAndExpand(placement.order().id()).toUri();
        return ResponseEntity.created(location).body(placement.order());
    }

    /** Story 1: the order, or 404. */
    @GetMapping("/{id}")
    public Order get(@PathVariable UUID id) {
        return orders.get(id);
    }

    /** Story 2: one page of a customer's orders. */
    @GetMapping
    public OrderPage list(@RequestParam @NotBlank String customerId,
                          @RequestParam(defaultValue = "0") @Min(0) int page,
                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orders.listForCustomer(customerId, page, size);
    }

    /** Story 2: replace the items while the order is still CREATED. */
    @PutMapping("/{id}")
    public Order updateItems(@PathVariable UUID id, @Valid @RequestBody UpdateOrderItemsRequest request) {
        return orders.updateItems(id, request);
    }

    /** Story 2: cancel the order. */
    @PostMapping("/{id}/cancel")
    public Order cancel(@PathVariable UUID id) {
        return orders.cancel(id);
    }

    /** A key is 1 to 255 characters; an empty or longer key is a 400 naming the header. */
    private static void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey != null && (idempotencyKey.isEmpty() || idempotencyKey.length() > 255)) {
            throw new InvalidInputException(Map.of(
                    "idempotencyKey", "Idempotency-Key must be between 1 and 255 characters"));
        }
    }
}
