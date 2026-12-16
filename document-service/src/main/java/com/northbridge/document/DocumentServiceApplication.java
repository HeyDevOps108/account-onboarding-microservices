package com.northbridge.document;

import com.northbridge.common.config.DatabaseGuard;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Import;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Document Service
 * Signed document upload and management service
 */
@SpringBootApplication
@Import(DatabaseGuard.class)
public class DocumentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocumentServiceApplication.class, args);
    }

}
