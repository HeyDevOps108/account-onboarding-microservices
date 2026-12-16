package com.northbridge.common.config;

import java.net.URI;
import java.net.URISyntaxException;

/** Validate service base URLs at startup, without putting their contents in exceptions. */
public final class ServiceEndpoint {
    private ServiceEndpoint() {}

    public static String http(String property, String value) {
        try {
            URI uri = new URI(value.trim());
            if (("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getRawUserInfo() == null
                    && uri.getRawQuery() == null && uri.getRawFragment() == null
                    && uri.getPort() != 0 && uri.getPort() <= 65535) {
                return uri.toString().replaceFirst("/+$", "");
            }
        } catch (URISyntaxException ignored) {
            // URI parser messages can contain supplied credentials.
        }
        throw new IllegalStateException(property + " must be an absolute HTTP(S) base URL without credentials");
    }
}
