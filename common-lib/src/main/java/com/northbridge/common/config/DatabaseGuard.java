package com.northbridge.common.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@Configuration(proxyBeanMethods = false)
public class DatabaseGuard {

    // Run before DataSource and JPA initialization, including when properties
    // are overridden through Spring's standard configuration sources.
    @Bean
    static BeanFactoryPostProcessor databaseGuard(Environment environment) {
        return factory -> validateDatabase(environment);
    }

    static void validateDatabase(Environment environment) {
        String url = required(environment, "spring.datasource.url", "DB_URL");
        if (!url.startsWith("jdbc:")) {
            throw new IllegalStateException("DB_URL must be a JDBC URL");
        }
        boolean localMemory = environment.acceptsProfiles(Profiles.of("local"))
                && url.startsWith("jdbc:h2:mem:");
        if (!localMemory) {
            required(environment, "spring.datasource.username", "DB_USERNAME");
            required(environment, "spring.datasource.password", "DB_PASSWORD");
            String ddl = environment.getProperty("spring.jpa.hibernate.ddl-auto");
            if (!"validate".equals(ddl) && !"none".equals(ddl)) {
                throw new IllegalStateException("Persistent databases require ddl-auto=validate or none");
            }
        }
    }

    private static String required(Environment environment, String property, String variable) {
        String value = environment.getProperty(property);
        if (value == null || value.isBlank() || value.startsWith("<") || value.startsWith("${")) {
            throw new IllegalStateException(variable + " must be configured");
        }
        return value;
    }
}
