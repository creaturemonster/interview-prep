package com.amigoscode.interview.flight;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Thin HTTP layer (Tasks 3 and 4): validate the body, delegate to the service, return its
 * verdict. No distance maths and no rule logic live here. An infeasible flight is a successful
 * assessment, so it returns 200; only bad input is an error (see {@link ApiExceptionHandler}).
 */
@RestController
@RequestMapping("/api/flights")
public class FlightPlanController {

    private static final Logger log = LoggerFactory.getLogger(FlightPlanController.class);

    private final FlightFeasibilityService service;

    public FlightPlanController(FlightFeasibilityService service) {
        this.service = service;
    }

    @PostMapping("/feasibility")
    public FeasibilityResponse assess(@Valid @RequestBody FlightPlanRequest request) {
        log.info("Assessing flight {}", request.flightNumber());
        return service.assess(FlightPlan.from(request));
    }
}
