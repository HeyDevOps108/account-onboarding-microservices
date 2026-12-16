package com.northbridge.auth.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseGuardTest {

    @Test
    void limitsDestructiveSchemaCreationToLocalInMemoryH2() {
        var env = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:h2:mem:unit")
                .withProperty("spring.jpa.hibernate.ddl-auto", "create-drop");
        assertThrows(IllegalStateException.class, () -> DatabaseGuard.validateDatabase(env));
        env.setActiveProfiles("local");
        assertDoesNotThrow(() -> DatabaseGuard.validateDatabase(env));
        env.setProperty("spring.datasource.url", "jdbc:h2:file:./existing");
        env.setProperty("spring.datasource.username", "test");
        env.setProperty("spring.datasource.password", UUID.randomUUID().toString());
        assertThrows(IllegalStateException.class, () -> DatabaseGuard.validateDatabase(env));
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");
        assertDoesNotThrow(() -> DatabaseGuard.validateDatabase(env));
    }

    @Test
    void rejectsAnEmptyPasswordWithoutPrintingItsContents() {
        var env = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:h2:file:./existing")
                .withProperty("spring.datasource.username", "test")
                .withProperty("spring.datasource.password", " ");
        assertTrue(assertThrows(IllegalStateException.class,
                () -> DatabaseGuard.validateDatabase(env)).getMessage().contains("DB_PASSWORD"));
    }
}
