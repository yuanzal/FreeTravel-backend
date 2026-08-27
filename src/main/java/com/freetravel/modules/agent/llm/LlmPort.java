package com.freetravel.modules.agent.llm;

import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.resource.dto.ResourceDtos;

import java.util.List;

public interface LlmPort {

    String promptVersion();

    AgentDtos.PlanningBrief parseIntent(AgentDtos.PlanRequest request);

    RouteDTO draftPlan(
            String taskId,
            AgentDtos.PlanningBrief brief,
            List<ResourceDtos.PoiBrief> pois,
            ReplanContext replanContext);

    /** M9-F4：基于已有行程 + 候选 POI 给出 3–5 条建议，不写库 */
    List<AgentDtos.SuggestionItem> suggest(
            RouteDTO route,
            Integer dayIndex,
            String userPrompt,
            List<ResourceDtos.PoiDetail> candidates);
}
