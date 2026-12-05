package com.example.besideCoding.assistant.agent;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.llm.ToolSpec;
import com.example.besideCoding.contest.dto.ContestResponseDTO;
import com.example.besideCoding.contest.service.ContestService;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/** Active, upcoming or past contests with their UTC windows. No problem content. */
@Component
@RequiredArgsConstructor
public class ListContestsTool implements AgentTool {

    private final ContestService contestService;

    @Override
    public ToolSpec spec() {
        return new ToolSpec("list_contests",
                "List contests by status with their start/end times (UTC) and participant counts.",
                Map.of("type", "object",
                        "properties", Map.of("status", Map.of("type", "string",
                                "enum", List.of("active", "upcoming", "past"),
                                "description", "Which contests to list")),
                        "required", List.of("status")));
    }

    @Override
    public String execute(JsonNode arguments, ToolContext context) {
        String status = arguments.path("status").asText("active");
        List<ContestResponseDTO> contests = switch (status) {
            case "upcoming" -> contestService.getUpcomingContests();
            case "past" -> contestService.getPastContests();
            default -> contestService.getActiveContests();
        };
        if (contests.isEmpty()) {
            return "No " + status + " contests.";
        }
        StringBuilder text = new StringBuilder();
        contests.stream().limit(10).forEach(c -> text.append("- ").append(c.getTitle())
                .append(" | starts ").append(c.getStartTime()).append(" UTC | ends ").append(c.getEndTime())
                .append(" UTC | ").append(c.getParticipantCount()).append(" participants\n"));
        return text.toString().trim();
    }
}
