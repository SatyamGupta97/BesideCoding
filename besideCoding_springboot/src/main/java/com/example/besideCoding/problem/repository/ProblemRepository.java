package com.example.besideCoding.problem.repository;

import com.example.besideCoding.problem.model.Problems;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProblemRepository extends JpaRepository<Problems, Integer>, JpaSpecificationExecutor<Problems> {

    @Query(value = "SELECT DISTINCT sub_category FROM problems WHERE status = 'Live' AND sub_category IS NOT NULL AND sub_category <> '' ORDER BY sub_category ASC", nativeQuery = true)
    List<String> findAllDistinctSubCategories();

    @Query(value = "SELECT DISTINCT company FROM problems WHERE status = 'Live' AND company IS NOT NULL AND company <> '' ORDER BY company ASC", nativeQuery = true)
    List<String> findAllDistinctCompanies();

    @Query("SELECT p.difficulty, COUNT(p) FROM Problems p WHERE p.status = com.example.besideCoding.problem.model.Problems.Status.Live GROUP BY p.difficulty")
    List<Object[]> countProblemsByDifficulty();

    List<Problems> findByStatusOrderByIdAsc(Problems.Status status);

    List<Problems> findByReportsGreaterThanOrderByReportsDesc(int reports);

    @Modifying(clearAutomatically = true)
    @Query("update Problems p set p.reports = p.reports + 1 where p.id = :id")
    int incrementReports(@Param("id") int id);
}
