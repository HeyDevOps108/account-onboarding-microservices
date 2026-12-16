package com.northbridge.common.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Optional Windows development convenience. Explicit Kafka properties always win. */
public class WslKafkaEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!environment.acceptsProfiles(Profiles.of("local & wsl"))
                || environment.containsProperty("KAFKA_BOOTSTRAP_SERVERS")
                || environment.containsProperty("SPRING_KAFKA_BOOTSTRAP_SERVERS")) {
            return;
        }
        // Only replace the local YAML fallback. Never replace a configured address or port.
        String address = environment.getProperty("spring.kafka.bootstrap-servers", "");
        if (!address.startsWith("localhost:")) {
            return;
        }
        Process process = null;
        try {
            process = new ProcessBuilder("wsl.exe", "hostname", "-I")
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(3, TimeUnit.SECONDS) || process.exitValue() != 0) {
                return;
            }
            try (var reader = process.inputReader()) {
                String line = reader.readLine();
                if (line == null) return;
                String ip = line.trim().split("\\s+")[0];
                if (ip.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) {
                    environment.getPropertySources().addLast(new MapPropertySource("wsl-kafka",
                            Map.of("KAFKA_BOOTSTRAP_SERVERS", ip + address.substring(address.indexOf(':')))));
                }
            }
        } catch (IOException ignored) {
            // WSL is optional. The local profile already supplies a fallback.
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }
}
