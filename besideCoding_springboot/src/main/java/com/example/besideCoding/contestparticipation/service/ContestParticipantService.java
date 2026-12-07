package com.example.besideCoding.contestparticipation.service;

import com.example.besideCoding.contest.model.Contest;
import com.example.besideCoding.contestparticipation.model.ContestParticipant;
import com.example.besideCoding.contestparticipation.repository.ContestParticipantRepository;
import com.example.besideCoding.signup.model.Users;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ContestParticipantService {

    private final ContestParticipantRepository repository;

    public boolean hasUserEndedContest(Users user, Contest contest) {
        return repository.findByUserAndContest(user, contest)
                .map(ContestParticipant::isEnded)
                .orElse(false);
    }

    public boolean hasUserJoined(Users user, Contest contest) {
        return repository.findByUserAndContest(user, contest).isPresent();
    }

    /** Safe to call twice at once (e.g. a double-click): joining is a single insert-if-absent. */
    @Transactional
    public void markUserJoined(int userId, int contestId) {
        repository.insertIfAbsent(userId, contestId, LocalDateTime.now());
    }

    public boolean markUserEnded(Users user, Contest contest) {
        Optional<ContestParticipant> participantOpt = repository.findByUserAndContest(user, contest);

        if (participantOpt.isPresent()) {
            ContestParticipant cp = participantOpt.get();
            cp.setEnded(true);
            repository.save(cp);
            return true; // The record was found and updated.
        }

        return false; // No record was found.
    }

    public int countContestsByUser(Users user) {
        return repository.countByUser(user);
    }

    public int countUsersByContest(Contest contest) {
        return repository.countByContest(contest);
    }
}
