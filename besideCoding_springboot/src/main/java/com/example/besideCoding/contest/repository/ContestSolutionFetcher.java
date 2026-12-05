package com.example.besideCoding.contest.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.example.besideCoding.contest.dto.ContestSolutionDTO;
import com.example.besideCoding.problem.AnswerKey;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Post-contest review data: every contest problem with its solution, the correct answer and
 * the caller's own answer. {@code ContestService} only calls this once the contest has ended.
 */
@Repository
public class ContestSolutionFetcher {

    @PersistenceContext
    private EntityManager em;

    @SuppressWarnings("unchecked")
    public List<ContestSolutionDTO> getUserSolutionsForContest(Integer contestId, Integer userId) {
        // Ordered by contest_problem.id so the index matches /contests/{id}/problem/{index}.
        String sql = """
            SELECT
                p.id AS problem_id,
                cs.answer,
                p.title, p.description, p.problem_type, p.additional_info,
                p.solution, p.company, p.difficulty, p.category, p.sub_category,
                p.likes, p.dislikes, p.views
            FROM contest_problem cp
            JOIN problems p ON cp.problem_id = p.id
            LEFT JOIN contest_submissions cs
                   ON cs.problem_id = p.id
                  AND cs.user_id = :userId
                  AND cs.contest_id = :contestId
            WHERE cp.contest_id = :contestId
            ORDER BY cp.id ASC
            """;

        List<Object[]> results = em.createNativeQuery(sql)
                .setParameter("contestId", contestId)
                .setParameter("userId", userId)
                .getResultList();

        List<ContestSolutionDTO> list = new ArrayList<>();
        for (Object[] row : results) {
            ContestSolutionDTO dto = new ContestSolutionDTO();
            dto.setId(((Number) row[0]).intValue());
            dto.setUserAnswer((String) row[1]);
            dto.setTitle((String) row[2]);
            dto.setDescription((String) row[3]);
            dto.setProblemType(row[4] == null ? null : row[4].toString());
            dto.setAdditionalInfo((String) row[5]);
            dto.setCorrectAnswer(AnswerKey.of((String) row[5]).orElse(null));
            dto.setSolution((String) row[6]);
            dto.setCompany((String) row[7]);
            dto.setDifficulty((String) row[8]);
            dto.setCategory((String) row[9]);
            dto.setSubCategory((String) row[10]);
            dto.setLikes(row[11] != null ? ((Number) row[11]).intValue() : 0);
            dto.setDislikes(row[12] != null ? ((Number) row[12]).intValue() : 0);
            dto.setViews(row[13] != null ? ((Number) row[13]).intValue() : 0);
            list.add(dto);
        }
        return list;
    }
}
