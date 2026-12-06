package com.example.besideCoding.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {

    private final DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();

    @Test
    void convertsANeonStyleUrlToJdbcSettings() {
        Map<String, Object> settings = DatabaseUrlEnvironmentPostProcessor.toSpringDatasource(
                "postgresql://app_user:s3cr%40t@ep-demo-123.c-5.ap-southeast-1.aws.neon.tech/neondb?channel_binding=require&sslmode=require");

        assertThat(settings).containsEntry("SPRING_DATASOURCE_URL",
                "jdbc:postgresql://ep-demo-123.c-5.ap-southeast-1.aws.neon.tech/neondb?channelBinding=require&sslmode=require");
        assertThat(settings).containsEntry("SPRING_DATASOURCE_USERNAME", "app_user");
        assertThat(settings).containsEntry("SPRING_DATASOURCE_PASSWORD", "s3cr@t");   // URL-decoded
    }

    @Test
    void keepsAnExplicitPortAndAcceptsThePostgresScheme() {
        Map<String, Object> settings = DatabaseUrlEnvironmentPostProcessor.toSpringDatasource(
                "postgres://u:p@db.internal:5433/app");

        assertThat(settings).containsEntry("SPRING_DATASOURCE_URL", "jdbc:postgresql://db.internal:5433/app");
    }

    @Test
    void rejectsUrlsThatAreNotPostgres() {
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.toSpringDatasource("mysql://u:p@h/db"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.toSpringDatasource("postgresql://u:p@h"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void explicitSpringDatasourceSettingsWin() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("SPRING_DATASOURCE_URL", "jdbc:postgresql://compose-db:5432/besidecoding")
                .withProperty("DATABASE_URL", "postgresql://u:p@neon.example/neondb");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("SPRING_DATASOURCE_URL")).isEqualTo("jdbc:postgresql://compose-db:5432/besidecoding");
        assertThat(environment.getPropertySources().contains(DatabaseUrlEnvironmentPostProcessor.SOURCE_NAME)).isFalse();
    }

    @Test
    void prefersTheUnpooledUrlAndFillsTheSpringPlaceholders() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://u:p@ep-x-pooler.neon.tech/neondb?sslmode=require")
                .withProperty("DATABASE_URL_UNPOOLED", "postgresql://u:p@ep-x.neon.tech/neondb?sslmode=require");

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("SPRING_DATASOURCE_URL")).isEqualTo("jdbc:postgresql://ep-x.neon.tech/neondb?sslmode=require");
        assertThat(environment.getProperty("SPRING_DATASOURCE_USERNAME")).isEqualTo("u");
    }

    @Test
    void doesNothingWithoutADatabaseUrl() {
        MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("SPRING_DATASOURCE_URL")).isNull();
    }
}
