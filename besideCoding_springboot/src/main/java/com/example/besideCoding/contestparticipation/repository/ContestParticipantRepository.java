package com.example.besideCoding.contestparticipation.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.besideCoding.contest.model.Contest;
import com.example.besideCoding.contestparticipation.model.ContestParticipant;
import com.example.besideCoding.signup.model.Users;

public interface ContestParticipantRepository extends JpaRepository<ContestParticipant, Long> {

    Optional<ContestParticipant> findByUserAndContest(Users user, Contest contest);

    Optional<ContestParticipant> findByUser_IdAndContest_Id(int userId, int contestId);

    /**
     * Records that the user joined the contest unless they already have; one atomic statement, so
     * simultaneous join requests can't collide on the unique (user, contest) key.
     */
    @Modifying
    @Query(value = """
            INSERT INTO contest_participant (user_id, contest_id, joined_at, ended)
            VALUES (:userId, :contestId, :joinedAt, false)
            ON CONFLICT (user_id, contest_id) DO NOTHING
            """, nativeQuery = true)
    void insertIfAbsent(@Param("userId") int userId,
                        @Param("contestId") int contestId,
                        @Param("joinedAt") LocalDateTime joinedAt);

    int countByUser(Users user);

    int countByContest(Contest contest);

    List<ContestParticipant> findByContest(Contest contest);

    void deleteByContest(Contest contest);

    /**
     * True while the user is taking part in a contest whose window contains {@code now}.
     * Used to keep assistant hints away from anyone in a running contest.
     */
    @Query("""
            select count(participant) > 0
            from ContestParticipant participant
            where participant.user.id = :userId
              and participant.ended = false
              and participant.contest.startTime <= :now
              and participant.contest.endTime >= :now
            """)
    boolean isUserInActiveContest(@Param("userId") int userId, @Param("now") LocalDateTime now);
}
