package com.example.besideCoding.discussion.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.besideCoding.discussion.model.Discussion;

public interface DiscussionRepository extends JpaRepository<Discussion, Integer> {

    /**
     * One query for every filter combination. Aliases are quoted so PostgreSQL keeps their
     * case and they map onto {@link DiscussionProjection}'s getters.
     */
    @Query(value = """
        SELECT d.id AS "discussionId", d.user_id AS "userId", d.title AS "title",
               d.description AS "description", d.likes AS "likes", d.dislikes AS "dislikes",
               d.views AS "views", d.type AS "type", d.created_at AS "createdAt",
               u.name AS "username"
        FROM discussion d
        LEFT JOIN users u ON d.user_id = u.id
        WHERE (CAST(:type AS VARCHAR) IS NULL OR d.type = CAST(:type AS VARCHAR))
        ORDER BY
            CASE WHEN :sort = 'mostLiked' THEN d.likes END DESC,
            d.created_at DESC
        """, nativeQuery = true)
    List<DiscussionProjection> search(@Param("type") String type, @Param("sort") String sort);
}
