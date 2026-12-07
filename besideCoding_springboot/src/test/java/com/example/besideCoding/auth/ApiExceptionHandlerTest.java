package com.example.besideCoding.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void aDuplicateKeyBecomesA409WithAMessage() {
        var ex = new DataIntegrityViolationException("could not execute statement",
                new SQLException("duplicate key value violates unique constraint", ApiExceptionHandler.UNIQUE_VIOLATION));

        var response = handler.handle(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).containsKey("message");
    }

    @Test
    void otherIntegrityErrorsStayServerErrorsButStillCarryAMessage() {
        var ex = new DataIntegrityViolationException("could not execute statement",
                new SQLException("null value in column violates not-null constraint", "23502"));

        var response = handler.handle(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).containsKey("message");
    }
}
