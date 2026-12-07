package com.example.besideCoding.contestsubmission;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.example.besideCoding.contestparticipation.service.ContestParticipantService;
import com.example.besideCoding.contestsubmission.dto.ContestSubmissionRequest;
import com.example.besideCoding.contestsubmission.service.ContestSubmissionService;

/**
 * Fires many identical requests at the same instant, as a double-click or a retrying client would,
 * and checks that every one succeeds and the database holds exactly one row.
 *
 * Needs a real PostgreSQL with db/schema.sql applied (ON CONFLICT is PostgreSQL syntax):
 *   IT_DATABASE_URL=jdbc:postgresql://localhost:5432/besidecoding_it ./mvnw test -Dtest=ContestConcurrencyIT
 * Optional: IT_DATABASE_USERNAME, IT_DATABASE_PASSWORD.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "IT_DATABASE_URL", matches = ".+")
class ContestConcurrencyIT {

    private static final int PARALLEL_REQUESTS = 16;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("IT_DATABASE_URL"));
        registry.add("spring.datasource.username", () -> envOr("IT_DATABASE_USERNAME", System.getProperty("user.name")));
        registry.add("spring.datasource.password", () -> envOr("IT_DATABASE_PASSWORD", ""));
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ContestSubmissionService submissionService;
    @Autowired private ContestParticipantService participantService;

    private int userId;
    private int contestId;
    private int problemId;

    @BeforeEach
    void seedARunningContest() {
        String tag = "it-" + System.nanoTime();
        userId = jdbc.queryForObject(
                "INSERT INTO users (name, email, password) VALUES (?, ?, NULL) RETURNING id",
                Integer.class, tag, tag + "@example.com");
        LocalDateTime now = LocalDateTime.now();
        contestId = jdbc.queryForObject(
                "INSERT INTO contests (title, start_time, end_time) VALUES (?, ?, ?) RETURNING id",
                Integer.class, tag, now.minusDays(1), now.plusDays(1));
        problemId = jdbc.queryForObject(
                "INSERT INTO problems (title, problem_type, additional_info, status) VALUES (?, 'Integer', '{\"answer\":\"42\"}', 'Live') RETURNING id",
                Integer.class, tag);
        jdbc.update("INSERT INTO contest_problem (contest_id, problem_id) VALUES (?, ?)", contestId, problemId);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM contests WHERE id = ?", contestId);   // cascades to participants, submissions, contest_problem
        jdbc.update("DELETE FROM problems WHERE id = ?", problemId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }

    @Test
    void simultaneousJoinsAllSucceedAndCreateOneParticipant() throws Exception {
        List<Throwable> failures = runAtOnce(() -> {
            participantService.markUserJoined(userId, contestId);
            return null;
        });

        assertThat(failures).isEmpty();
        assertThat(count("SELECT count(*) FROM contest_participant WHERE user_id = ? AND contest_id = ?")).isEqualTo(1);
    }

    @Test
    void simultaneousSubmissionsAllSucceedAndKeepOneAnswer() throws Exception {
        jdbc.update("INSERT INTO contest_participant (user_id, contest_id, joined_at, ended) VALUES (?, ?, now(), false)",
                userId, contestId);
        ContestSubmissionRequest request = new ContestSubmissionRequest();
        request.setContestId(contestId);
        request.setProblemId(problemId);
        request.setAnswer("42");

        List<Throwable> failures = runAtOnce(() -> {
            submissionService.submitAnswer(userId, request);
            return null;
        });

        assertThat(failures).isEmpty();
        assertThat(count("SELECT count(*) FROM contest_submissions WHERE user_id = ? AND contest_id = ?")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT is_correct FROM contest_submissions WHERE user_id = ? AND contest_id = ?",
                Boolean.class, userId, contestId)).isTrue();
    }

    @Test
    void aLaterAnswerReplacesTheEarlierOne() {
        jdbc.update("INSERT INTO contest_participant (user_id, contest_id, joined_at, ended) VALUES (?, ?, now(), false)",
                userId, contestId);
        ContestSubmissionRequest request = new ContestSubmissionRequest();
        request.setContestId(contestId);
        request.setProblemId(problemId);

        request.setAnswer("41");
        submissionService.submitAnswer(userId, request);
        request.setAnswer(" 42 ");
        submissionService.submitAnswer(userId, request);

        assertThat(count("SELECT count(*) FROM contest_submissions WHERE user_id = ? AND contest_id = ?")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT answer FROM contest_submissions WHERE user_id = ? AND contest_id = ?",
                String.class, userId, contestId)).isEqualTo("42");
        assertThat(jdbc.queryForObject(
                "SELECT is_correct FROM contest_submissions WHERE user_id = ? AND contest_id = ?",
                Boolean.class, userId, contestId)).isTrue();
    }

    /** Starts every task at the same instant and returns the exceptions they threw. */
    private List<Throwable> runAtOnce(Callable<Void> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(PARALLEL_REQUESTS);
        CountDownLatch ready = new CountDownLatch(PARALLEL_REQUESTS);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Void>> results = new ArrayList<>();
        for (int i = 0; i < PARALLEL_REQUESTS; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return task.call();
            }));
        }
        ready.await();
        go.countDown();
        List<Throwable> failures = new ArrayList<>();
        for (Future<Void> result : results) {
            try {
                result.get();
            } catch (java.util.concurrent.ExecutionException e) {
                failures.add(e.getCause());
            }
        }
        pool.shutdown();
        return failures;
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class, userId, contestId);
    }

    private static String envOr(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
