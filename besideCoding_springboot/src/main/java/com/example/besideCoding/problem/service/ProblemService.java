package com.example.besideCoding.problem.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.problem.dto.ProblemContributionRequestDTO;
import com.example.besideCoding.problem.model.Problems;
import com.example.besideCoding.problem.repository.ProblemRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.persistence.criteria.Predicate;

@Service
public class ProblemService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> DIFFICULTIES = Set.of("Easy", "Medium", "Hard");

    private final ProblemRepository problemRepository;

    public ProblemService(ProblemRepository problemRepository) {
        this.problemRepository = problemRepository;
    }

    /** Live problems matching every filter that is set; empty filters are ignored. */
    public List<Problems> getProblems(String category, List<String> subCategories, List<String> companies, String searchTerm) {
        String effectiveCategory = StringUtils.hasText(category) && !category.equalsIgnoreCase("All Problems")
                ? category.trim() : null;
        String effectiveSearch = StringUtils.hasText(searchTerm) ? searchTerm.trim().toLowerCase() : null;
        List<String> effectiveSubCategories = nonBlank(subCategories);
        List<String> effectiveCompanies = nonBlank(companies);

        Specification<Problems> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), Problems.Status.Live));
            if (effectiveCategory != null) {
                predicates.add(cb.equal(root.get("category"), effectiveCategory));
            }
            if (!effectiveSubCategories.isEmpty()) {
                predicates.add(root.get("subCategory").in(effectiveSubCategories));
            }
            if (!effectiveCompanies.isEmpty()) {
                predicates.add(root.get("company").in(effectiveCompanies));
            }
            if (effectiveSearch != null) {
                predicates.add(cb.like(cb.lower(root.get("title")), "%" + escapeLike(effectiveSearch) + "%", '\\'));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return problemRepository.findAll(spec, Sort.by("id"));
    }

    public Problems getProblemById(int id) {
        return problemRepository.findById(id).orElse(null);
    }

    public List<String> getAllSubCategories() {
        List<String> subCategories = problemRepository.findAllDistinctSubCategories();
        return subCategories != null ? subCategories : Collections.emptyList();
    }

    public List<String> getAllCompanies() {
        List<String> companies = problemRepository.findAllDistinctCompanies();
        return companies != null ? companies : Collections.emptyList();
    }

    public Map<String, Long> getProblemCountsByDifficulty() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Object[] row : problemRepository.countProblemsByDifficulty()) {
            String difficulty = row[0] == null ? "Unknown" : StringUtils.capitalize(row[0].toString().trim().toLowerCase());
            counts.merge(difficulty, ((Number) row[1]).longValue(), Long::sum);
        }
        return counts;
    }

    @Transactional
    public void contributeProblem(ProblemContributionRequestDTO dto) {
        if (!StringUtils.hasText(dto.getTitle()) || !StringUtils.hasText(dto.getDescription())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title and description are required.");
        }
        if (!StringUtils.hasText(dto.getAnswer())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An answer is required.");
        }
        Problems.ProblemType type;
        try {
            type = Problems.ProblemType.valueOf(dto.getProblemType());
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Problem type must be Integer or MCQ.");
        }
        if (dto.getDifficulty() != null && !DIFFICULTIES.contains(dto.getDifficulty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Difficulty must be Easy, Medium or Hard.");
        }

        Map<String, Object> info = new LinkedHashMap<>();
        if (type == Problems.ProblemType.MCQ) {
            List<String> options = nonBlank(dto.getOptions());
            if (options.size() < 2) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "MCQ problems need at least two options.");
            }
            if (options.stream().noneMatch(option -> option.trim().equalsIgnoreCase(dto.getAnswer().trim()))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The correct answer must match one of the options.");
            }
            info.put("options", options);
        }
        info.put("answer", dto.getAnswer().trim());

        Problems problem = new Problems();
        problem.setTitle(dto.getTitle().trim());
        problem.setDescription(dto.getDescription());
        problem.setProblemType(type);
        problem.setSolution(dto.getSolution());
        problem.setCategory(dto.getCategory());
        problem.setDifficulty(dto.getDifficulty());
        problem.setSubCategory(dto.getSubCategory());
        problem.setCompany(dto.getCompany());
        problem.setStatus(Problems.Status.Need_Approval);
        try {
            problem.setAdditionalInfo(MAPPER.writeValueAsString(info));
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not store the answer.");
        }
        problemRepository.save(problem);
    }

    /** A user flagged the problem as wrong or unclear; admins see it in the review queue. */
    @Transactional
    public void reportProblem(int problemId) {
        if (problemRepository.incrementReports(problemId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Problem not found");
        }
    }

    public List<Problems> getReportedProblems() {
        return problemRepository.findByReportsGreaterThanOrderByReportsDesc(0);
    }

    // ---- Admin review ----

    public List<Problems> getProblemsByStatus(Problems.Status status) {
        return problemRepository.findByStatusOrderByIdAsc(status);
    }

    @Transactional
    public Problems setStatus(int problemId, Problems.Status status) {
        Problems problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Problem not found"));
        problem.setStatus(status);
        return problemRepository.save(problem);
    }

    private static List<String> nonBlank(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream().filter(StringUtils::hasText).map(String::trim).toList();
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
