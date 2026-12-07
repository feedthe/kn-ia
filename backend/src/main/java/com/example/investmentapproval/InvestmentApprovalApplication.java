package com.example.investmentapproval;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class InvestmentApprovalApplication {

    public static void main(String[] args) {
        SpringApplication.run(InvestmentApprovalApplication.class, args);
    }
}
