package com.cydmodulares.platform.shared.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Accepts the standard {@code DATABASE_URL} form used by Render
 * ({@code postgresql://user:password@host/database}) and exposes it as the
 * discrete DB_* properties the application already consumes.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (databaseUrl == null || databaseUrl.isBlank()) {
            return;
        }
        if (!databaseUrl.startsWith("postgres://") && !databaseUrl.startsWith("postgresql://")) {
            return;
        }

        URI uri = URI.create(databaseUrl);
        Map<String, Object> derived = new HashMap<>();

        if (environment.getProperty("DB_URL") == null && uri.getHost() != null) {
            StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
            if (uri.getPort() > 0) {
                jdbc.append(':').append(uri.getPort());
            }
            if (uri.getPath() != null) {
                jdbc.append(uri.getPath());
            }
            if (uri.getQuery() != null) {
                jdbc.append('?').append(uri.getQuery());
            }
            derived.put("DB_URL", jdbc.toString());
        }

        String userInfo = uri.getUserInfo();
        if (userInfo != null) {
            int separator = userInfo.indexOf(':');
            String user = separator >= 0 ? userInfo.substring(0, separator) : userInfo;
            String password = separator >= 0 ? userInfo.substring(separator + 1) : "";
            if (environment.getProperty("DB_USER") == null) {
                derived.put("DB_USER", URLDecoder.decode(user, StandardCharsets.UTF_8));
            }
            if (environment.getProperty("DB_PASSWORD") == null) {
                derived.put("DB_PASSWORD", URLDecoder.decode(password, StandardCharsets.UTF_8));
            }
        }

        if (!derived.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource("databaseUrl", derived));
        }
    }
}
