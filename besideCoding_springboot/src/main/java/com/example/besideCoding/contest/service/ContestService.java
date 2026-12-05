package com.example.besideCoding.contest.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.besideCoding.contest.dto.ContestCreateRequestDTO;
import com.example.besideCoding.contest.dto.ContestProblemDTO;
import com.example.besideCoding.contest.dto.ContestResponseDTO;
import com.example.besideCoding.contest.dto.ContestSolutionDTO;
import com.example.besideCoding.contest.dto.ContestUpdateRequestDTO;
import com.example.besideCoding.contest.dto.ProblemRefDTO;
import com.example.besideCoding.contest.model.Contest;
import com.example.besideCoding.contest.model.ContestProblem;
import com.example.besideCoding.contest.repository.ContestProblemRepository;
import com.example.besideCoding.contest.repository.ContestRepository;
import com.example.besideCoding.contest.repository.ContestSolutionFetcher;
import com.example.besideCoding.contestparticipation.repository.ContestParticipantRepository;
import com.example.besideCoding.contestparticipation.service.ContestParticipantService;
import com.example.besideCoding.contestsubmission.repository.ContestSubmissionRepository;
import com.example.besideCoding.problem.model.Problems;
import com.example.besideCoding.problem.repository.ProblemRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ContestService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ContestRepository contestRepository;
    private final ProblemRepository problemRepository;
    private final ContestProblemRepository contestProblemRepository;
    private final ContestParticipantService contestParticipantService;
    private final ContestParticipantRepository contestParticipantRepository;
    private final ContestSubmissionRepository contestSubmissionRepository;
    private final ContestSolutionFetcher contestSolutionFetcher;

    // ---- Admin ----

    @Transactional
    public void createContest(ContestCreateRequestDTO dto) {
        validateDetails(dto.getTitle(), dto.getStartTime(), dto.getEndTime());

        Contest contest = new Contest();
        contest.setTitle(dto.getTitle().trim());
        contest.setDescription(dto.getDescription());
        contest.setStartTime(dto.getStartTime());
        contest.setEndTime(dto.getEndTime());
        contest.setVisible(dto.isVisible());
        contestRepository.save(contest);

        if (dto.getProblems() != null) {
            for (ProblemRefDTO ref : dto.getProblems()) {
                Problems problem;
                if (ref.getId() != null) {
                    problem = problemRepository.findById(ref.getId())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Problem not found: " + ref.getId()));
                } else {
                    Problems newProblem = new Problems();
                    newProblem.setTitle(ref.getTitle());
                    newProblem.setDescription(ref.getDescription());
                    newProblem.setStatus(Problems.Status.Need_Approval);
                    problem = problemRepository.save(newProblem);
                }
                ContestProblem cp = new ContestProblem();
                cp.setContest(contest);
                cp.setProblem(problem);
                contestProblemRepository.save(cp);
            }
        }
    }

    @Transactional
    public ContestResponseDTO updateContest(int contestId, ContestUpdateRequestDTO dto) {
        Contest contest = find(contestId);
        String title = dto.getTitle() != null ? dto.getTitle() : contest.getTitle();
        LocalDateTime start = dto.getStartTime() != null ? dto.getStartTime() : contest.getStartTime();
        LocalDateTime end = dto.getEndTime() != null ? dto.getEndTime() : contest.getEndTime();
        validateDetails(title, start, end);

        contest.setTitle(title.trim());
        if (dto.getDescription() != null) {
            contest.setDescription(dto.getDescription());
        }
        contest.setStartTime(start);
        contest.setEndTime(end);
        if (dto.getVisible() != null) {
            contest.setVisible(dto.getVisible());
        }
        return toDto(contestRepository.save(contest));
    }

    @Transactional
    public void deleteContest(int contestId) {
        Contest contest = find(contestId);
        contestSubmissionRepository.deleteByContestId(contestId);
        contestParticipantRepository.deleteByContest(contest);
        contestRepository.delete(contest); // contest_problem rows cascade
    }

    public List<ContestResponseDTO> getAllContests() {
        return contestRepository.findAll().stream().map(this::toDto).toList();
    }

    // ---- Public ----

    public List<ContestResponseDTO> getUpcomingContests() {
        return contestRepository.findByStartTimeAfter(LocalDateTime.now()).stream().map(this::toDto).toList();
    }

    public List<ContestResponseDTO> getActiveContests() {
        LocalDateTime now = LocalDateTime.now();
        return contestRepository.findByStartTimeBeforeAndEndTimeAfter(now, now).stream().map(this::toDto).toList();
    }

    public List<ContestResponseDTO> getPastContests() {
        return contestRepository.findByEndTimeBefore(LocalDateTime.now()).stream().map(this::toDto).toList();
    }

    public ContestResponseDTO getContestById(Integer id) {
        return toDto(find(id));
    }

    /** Problem statements, hidden until the contest starts (admins can always see them). */
    public List<ContestProblemDTO> getContestProblems(Integer contestId, boolean admin) {
        Contest contest = find(contestId);
        requireStarted(contest, admin);
        List<ContestProblemDTO> result = new ArrayList<>();
        for (ContestProblem cp : contest.getContestProblems()) {
            result.add(toProblemDto(cp.getProblem()));
        }
        return result;
    }

    public ContestProblemDTO getProblemByIndex(Integer contestId, int index, boolean admin) {
        Contest contest = find(contestId);
        requireStarted(contest, admin);
        List<ContestProblem> problems = contest.getContestProblems();
        if (index < 0 || index >= problems.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid problem index: " + index);
        }
        return toProblemDto(problems.get(index).getProblem());
    }

    /** Solutions and correct answers, only once the contest is over. */
    public List<ContestSolutionDTO> getUserSolutions(Integer contestId, int userId, boolean admin) {
        Contest contest = find(contestId);
        if (!admin && !LocalDateTime.now().isAfter(contest.getEndTime())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solutions are available after the contest ends.");
        }
        return contestSolutionFetcher.getUserSolutionsForContest(contestId, userId);
    }

    // ---- Helpers ----

    private Contest find(Integer id) {
        return contestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contest not found."));
    }

    private static void requireStarted(Contest contest, boolean admin) {
        if (!admin && LocalDateTime.now().isBefore(contest.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This contest has not started yet.");
        }
    }

    private static void validateDetails(String title, LocalDateTime start, LocalDateTime end) {
        if (!StringUtils.hasText(title)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A contest title is required.");
        }
        if (start == null || end == null || !end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The end time must be after the start time.");
        }
    }

    private ContestResponseDTO toDto(Contest contest) {
        ContestResponseDTO dto = new ContestResponseDTO();
        dto.setId(contest.getId());
        dto.setTitle(contest.getTitle());
        dto.setDescription(contest.getDescription());
        dto.setStartTime(contest.getStartTime());
        dto.setEndTime(contest.getEndTime());
        dto.setVisible(contest.isVisible());
        dto.setCreatedAt(contest.getCreatedAt());
        dto.setParticipantCount(contestParticipantService.countUsersByContest(contest));
        return dto;
    }

    @SuppressWarnings("unchecked")
    private static ContestProblemDTO toProblemDto(Problems p) {
        List<String> options = null;
        if (p.getAdditionalInfo() != null && !p.getAdditionalInfo().isBlank()) {
            try {
                JsonNode info = MAPPER.readTree(p.getAdditionalInfo());
                if (info.has("options")) {
                    options = MAPPER.convertValue(info.get("options"), List.class);
                }
            } catch (Exception e) {
                options = null; // a malformed row should not take the whole contest down
            }
        }
        String problemType = p.getProblemType() != null ? p.getProblemType().name() : null;
        return new ContestProblemDTO(p.getId(), p.getTitle(), p.getDescription(), options, problemType);
    }
}
