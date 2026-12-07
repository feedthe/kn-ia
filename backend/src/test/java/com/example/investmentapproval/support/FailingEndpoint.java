package com.example.investmentapproval.support;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoint that fails with an unexpected exception, to check how real 500 errors reach clients. */
@RestController
public class FailingEndpoint {

    public static final String PATH = "/api/v1/test/unexpected-failure";

    @GetMapping(PATH)
    String fail() {
        throw new IllegalStateException("Simulated bug");
    }
}
