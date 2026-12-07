package com.example.besideCoding.contestsubmission.repository;

import java.sql.Timestamp;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.besideCoding.contestsubmission.model.ContestSubmission;

public interface ContestSubmissionRepository extends JpaRepository<ContestSubmission, Integer> {

    /**
     * Saves the user's answer to one contest question, replacing any earlier answer, in a single
     * atomic statement. Reading first and then inserting would let two simultaneous requests (a
     * double-click) both see "no answer yet" and both insert, so one would fail on the unique key.
     */
    @Modifying
    @Query(value = """
            INSERT INTO contest_submissions (user_id, contest_id, problem_id, answer, is_correct, submitted_at)
            VALUES (:userId, :contestId, :problemId, :answer, :correct, :submittedAt)
            ON CONFLICT (user_id, contest_id, problem_id)
            DO UPDATE SET answer = EXCLUDED.answer,
                          is_correct = EXCLUDED.is_correct,
                          submitted_at = EXCLUDED.submitted_at
            """, nativeQuery = true)
    void upsertAnswer(@Param("userId") int userId,
                      @Param("contestId") int contestId,
                      @Param("problemId") int problemId,
                      @Param("answer") String answer,
                      @Param("correct") boolean correct,
                      @Param("submittedAt") Timestamp submittedAt);

    List<ContestSubmission> findByContestId(int contestId);

    void deleteByContestId(int contestId);
}
