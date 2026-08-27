package com.freetravel.modules.agent.llm;

import com.freetravel.modules.itinerary.dto.RouteDTO;
import lombok.Data;

import java.util.List;

@Data
public class ReplanContext {

    private RouteDTO existingRoute;
    private List<String> lockedNodeIds;
    private Integer replanDayIndex;
    private boolean optimize;
    private boolean skipResearch;

    public boolean isReplan() {
        return existingRoute != null;
    }

    public static ReplanContext none() {
        return new ReplanContext();
    }
}
