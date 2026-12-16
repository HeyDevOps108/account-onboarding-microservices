package com.northbridge.application.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

@RestControllerAdvice
@Slf4j
public class DownstreamExceptionHandler {

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<String> handle(RestClientException failure) {
        if (failure instanceof HttpClientErrorException error) {
            int status = error.getStatusCode().value();
            if (status == 401 || status == 403 || status == 404) {
                return ResponseEntity.status(status).build();
            }
        }
        log.error("Downstream HTTP call failed ({})", failure.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("Dependent service unavailable");
    }
}
