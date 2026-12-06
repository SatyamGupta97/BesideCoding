package com.example.besideCoding.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

/**
 * Lets the app connect with a single {@code DATABASE_URL} (the {@code postgresql://user:pass@host/db}
 * form that Neon, Render and Heroku hand out) instead of three {@code SPRING_DATASOURCE_*} variables.
 *
 * <p>Explicit {@code SPRING_DATASOURCE_URL} always wins, so Docker Compose and existing setups are
 * unchanged. {@code DATABASE_URL_UNPOOLED} is preferred over {@code DATABASE_URL} when both exist,
 * because HikariCP already pools connections inside the app.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String SOURCE_NAME = "databaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (StringUtils.hasText(environment.getProperty("SPRING_DATASOURCE_URL"))) {
            return;
        }
        String databaseUrl = firstNonBlank(
                environment.getProperty("DATABASE_URL_UNPOOLED"),
                environment.getProperty("DATABASE_URL"));
        if (databaseUrl == null) {
            return;
        }
        environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, toSpringDatasource(databaseUrl)));
    }

    /** Converts {@code postgres[ql]://user:pass@host[:port]/db?params} to Spring's datasource settings. */
    static Map<String, Object> toSpringDatasource(String databaseUrl) {
        URI uri = URI.create(databaseUrl.trim());
        String scheme = uri.getScheme();
        if (!"postgresql".equals(scheme) && !"postgres".equals(scheme)) {
            throw new IllegalArgumentException("DATABASE_URL must start with postgresql:// or postgres://");
        }
        if (uri.getHost() == null || uri.getPath() == null || uri.getPath().length() <= 1) {
            throw new IllegalArgumentException("DATABASE_URL must include a host and a database name");
        }

        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
        if (uri.getPort() != -1) {
            jdbc.append(':').append(uri.getPort());
        }
        jdbc.append(uri.getRawPath());
        String query = jdbcQuery(uri.getRawQuery());
        if (!query.isEmpty()) {
            jdbc.append('?').append(query);
        }

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("SPRING_DATASOURCE_URL", jdbc.toString());
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null) {
            int colon = userInfo.indexOf(':');
            String user = colon >= 0 ? userInfo.substring(0, colon) : userInfo;
            properties.put("SPRING_DATASOURCE_USERNAME", decode(user));
            if (colon >= 0) {
                properties.put("SPRING_DATASOURCE_PASSWORD", decode(userInfo.substring(colon + 1)));
            }
        }
        return properties;
    }

    /** libpq parameter names differ from the JDBC driver's in one case Neon uses: channel_binding. */
    private static String jdbcQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return "";
        }
        List<String> parameters = new ArrayList<>();
        for (String parameter : rawQuery.split("&")) {
            if (parameter.isEmpty()) {
                continue;
            }
            parameters.add(parameter.startsWith("channel_binding=")
                    ? "channelBinding=" + parameter.substring("channel_binding=".length())
                    : parameter);
        }
        return String.join("&", parameters);
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first;
        }
        return StringUtils.hasText(second) ? second : null;
    }
}
