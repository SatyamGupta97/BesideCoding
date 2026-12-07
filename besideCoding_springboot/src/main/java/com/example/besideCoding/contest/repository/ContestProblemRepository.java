package com.example.besideCoding.contest.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.besideCoding.contest.model.ContestProblem;
import com.example.besideCoding.problem.model.Problems;

public interface ContestProblemRepository extends JpaRepository<ContestProblem, Long> {

    boolean existsByContest_IdAndProblem_Id(int contestId, int problemId);

    /**
     * True when the problem is part of a contest running right now. Used to keep hints,
     * solutions and practice grading away from problems during a live contest. Hidden contests
     * count too: the lock errs on the side of protecting the contest.
     */
    @Query("""
            select count(cp) > 0
            from ContestProblem cp
            where cp.problem.id = :problemId
              and cp.contest.startTime <= :now
              and cp.contest.endTime >= :now
            """)
    boolean isProblemInActiveContest(@Param("problemId") int problemId, @Param("now") LocalDateTime now);

    /** Problems of every contest running right now, hidden contests included. */
    @Query("""
            select cp.problem
            from ContestProblem cp
            where cp.contest.startTime <= :now
              and cp.contest.endTime >= :now
            """)
    List<Problems> findProblemsInActiveContests(@Param("now") LocalDateTime now);
}
