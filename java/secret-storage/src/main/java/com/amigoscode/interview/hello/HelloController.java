package com.amigoscode.interview.hello;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the greeting. Authentication is handled entirely by the Spring Security
 * filter chain (see SecurityConfig); this controller contains no auth logic, so
 * its behaviour cannot drift from the rest of the application's.
 */
@RestController
public class HelloController {

    @GetMapping("/")
    public String hello() {
        return "Hello, welcome to the secret storage case!";
    }
}
