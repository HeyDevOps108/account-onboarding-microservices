package com.northbridge.application;

import com.northbridge.common.config.DatabaseGuard;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Import;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Application Service
 * Current account application persistence and processing
 */
@SpringBootApplication
@Import(DatabaseGuard.class)
public class ApplicationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApplicationServiceApplication.class, args);
    }

}
