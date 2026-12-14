package com.amigoscode.interview;

import com.amigoscode.interview.flight.FlightLimits;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(FlightLimits.class)
public class FlightFeasibilityApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlightFeasibilityApplication.class, args);
    }

}
