package com.example.besideCoding.contestsubmission.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.besideCoding.contestsubmission.model.ContestSubmission;

public interface ContestSubmissionRepository extends JpaRepository<ContestSubmission, Integer> {

    Optional<ContestSubmission> findFirstByUserIdAndContestIdAndProblemId(int userId, int contestId, int problemId);

    List<ContestSubmission> findByContestId(int contestId);

    void deleteByContestId(int contestId);
}
