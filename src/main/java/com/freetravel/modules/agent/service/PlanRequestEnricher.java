package com.freetravel.modules.agent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.user.dto.UserPreferenceDTO;
import com.freetravel.modules.user.service.UserPreferenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * M5-F3：登录用户规划时注入偏好（护照国、节奏、主题等）到 PlanRequest。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlanRequestEnricher {

    private final UserPreferenceService preferenceService;
    private final ObjectMapper objectMapper;

    public AgentDtos.PlanRequest enrich(Long userId, AgentDtos.PlanRequest request) {
        if (userId == null) {
            return request;
        }
        UserPreferenceDTO pref = preferenceService.get(userId);
        if (pref.getPassportCountry() != null && !pref.getPassportCountry().isBlank()) {
            if (request.getPassportCountry() == null || request.getPassportCountry().isBlank()) {
                request.setPassportCountry(pref.getPassportCountry());
            }
        }
        if (pref.getPreferenceJson() != null && !pref.getPreferenceJson().isBlank()) {
            mergePreferenceJson(request, pref.getPreferenceJson());
        }
        return request;
    }

    private void mergePreferenceJson(AgentDtos.PlanRequest request, String preferenceJson) {
        try {
            JsonNode root = objectMapper.readTree(preferenceJson);
            if (request.getBudget() == null && root.hasNonNull("budget")) {
                request.setBudget(root.get("budget").asText());
            }
            List<String> promptParts = new ArrayList<>();
            if (root.has("themes") && root.get("themes").isArray()) {
                for (JsonNode theme : root.get("themes")) {
                    if (theme.isTextual()) {
                        promptParts.add("喜欢" + theme.asText());
                    }
                }
            }
            if (root.hasNonNull("pace")) {
                String pace = root.get("pace").asText();
                if ("relaxed".equalsIgnoreCase(pace)) {
                    promptParts.add("不要太赶");
                } else if ("fast".equalsIgnoreCase(pace)) {
                    promptParts.add("节奏紧凑");
                }
            }
            if (root.hasNonNull("defaultPrompt")) {
                promptParts.add(root.get("defaultPrompt").asText());
            }
            if (!promptParts.isEmpty()) {
                String merged = String.join("，", promptParts);
                if (request.getUserPrompt() == null || request.getUserPrompt().isBlank()) {
                    request.setUserPrompt(merged);
                } else if (!request.getUserPrompt().contains(merged)) {
                    request.setUserPrompt(request.getUserPrompt() + "；" + merged);
                }
            }
        } catch (Exception ex) {
            log.warn("preferenceJson parse failed: {}", ex.getMessage());
        }
    }
}
