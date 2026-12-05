package com.example.besideCoding.assistant.agent;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.besideCoding.assistant.llm.ToolSpec;
import com.example.besideCoding.profile.dto.ProfileResponseDTO;
import com.example.besideCoding.profile.service.ProfileService;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/** The signed-in user's own practice statistics. */
@Component
@RequiredArgsConstructor
public class MyProgressTool implements AgentTool {

    private final ProfileService profileService;

    @Override
    public ToolSpec spec() {
        return new ToolSpec("get_my_progress",
                "Get the signed-in user's progress: problems solved by difficulty and topic, total submissions, "
                        + "contests joined and recently solved problems. Use it for questions like 'what should I practise next?'.",
                Map.of("type", "object", "properties", Map.of()));
    }

    @Override
    public String execute(JsonNode arguments, ToolContext context) {
        ProfileResponseDTO profile = profileService.getProfileData((long) context.userId());
        StringBuilder text = new StringBuilder();
        text.append("Solved: ").append(profile.getTotalSolved())
                .append(" (by difficulty ").append(profile.getAcceptedByDifficulty()).append(")\n");
        text.append("Total submissions: ").append(profile.getTotalSubmissions()).append('\n');
        text.append("Solved by topic: ").append(profile.getSubmissionsByTopic()).append('\n');
        text.append("Solved by category: ").append(profile.getSubmissionsByCategory()).append('\n');
        text.append("Contests joined: ").append(profile.getContestsParticipated()).append('\n');
        if (profile.getRecentSubmissions() != null && !profile.getRecentSubmissions().isEmpty()) {
            text.append("Recently solved: ");
            profile.getRecentSubmissions().stream().limit(5)
                    .forEach(item -> text.append(item.getTitle()).append("; "));
        }
        return text.toString().trim();
    }
}
