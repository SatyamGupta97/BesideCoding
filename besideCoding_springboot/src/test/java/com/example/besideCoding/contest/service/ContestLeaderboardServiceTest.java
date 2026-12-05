package com.example.besideCoding.contest.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.besideCoding.contest.dto.ContestLeaderboardDTO;
import com.example.besideCoding.contestsubmission.model.ContestSubmission;

class ContestLeaderboardServiceTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 10, 0);

    private static ContestSubmission submission(int user, boolean correct, int minutesIn) {
        ContestSubmission s = ContestSubmission.builder().userId(user).contestId(1).problemId(user * 10 + minutesIn).build();
        s.setCorrect(correct);
        s.setSubmittedAt(Timestamp.valueOf(START.plusMinutes(minutesIn)));
        return s;
    }

    @Test
    void ranksByScoreThenByEarlierFinish() {
        List<ContestSubmission> submissions = List.of(
                submission(1, true, 30), submission(1, false, 40),   // 4 - 1 = 3, finished 00:40
                submission(2, true, 50),                              // 4, finished 00:50
                submission(3, true, 20));                             // 4, finished 00:20

        List<ContestLeaderboardDTO> board = ContestLeaderboardService.rank(
                submissions, Map.of(1, "Ann", 2, "Bob", 3, "Cy"), START, 3);

        assertThat(board).extracting(ContestLeaderboardDTO::getName).containsExactly("Cy", "Bob", "Ann");
        assertThat(board.get(0).getRank()).isEqualTo(1);
        assertThat(board.get(0).getFinishTime()).isEqualTo("00:20:00");
        assertThat(board.get(2).getScore()).isEqualTo(3);
        assertThat(board.get(2).getCorrect()).isEqualTo(1);
        assertThat(board.get(2).getTotal()).isEqualTo(3);
    }

    @Test
    void finishTimesBeyondTenHoursSortNumerically() {
        List<ContestLeaderboardDTO> board = ContestLeaderboardService.rank(
                List.of(submission(1, true, 600), submission(2, true, 90)),
                Map.of(1, "Late", 2, "Early"), START, 1);

        assertThat(board).extracting(ContestLeaderboardDTO::getName).containsExactly("Early", "Late");
        assertThat(board.get(1).getFinishTime()).isEqualTo("10:00:00");
    }
}
