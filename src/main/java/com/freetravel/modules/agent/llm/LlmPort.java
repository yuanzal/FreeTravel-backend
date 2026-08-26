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
}
