package com.northbridge.onboarding;

import com.northbridge.common.config.DatabaseGuard;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Import;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Onboarding Service
 * BPMN workflow orchestration and process automation for account onboarding
 */
@SpringBootApplication
@Import(DatabaseGuard.class)
public class OnboardingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OnboardingServiceApplication.class, args);
    }

}
