package com.amigoscode.interview;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

// Task 11: caching on (in-memory ConcurrentMap cache by default; see README for the Redis trade-off).
@SpringBootApplication
@EnableCaching
public class InterviewPracticeApplication {

    public static void main(String[] args) {
        SpringApplication.run(InterviewPracticeApplication.class, args);
    }

}
