package com.freetravel.modules.agent.pipeline;

import com.freetravel.modules.itinerary.dto.RouteDTO;

/**
 * Agent 流水线进度回调，供 SSE step/partial 推送。
 */
public interface PipelineStepListener {

    PipelineStepListener NOOP = new PipelineStepListener() {
        @Override
        public void onStep(String phase, String status) {
        }

        @Override
        public void onPartial(RouteDTO draft) {
        }
    };

    void onStep(String phase, String status);

    void onPartial(RouteDTO draft);

    /** M3-F7：记录阶段详情（如 Intent brief）供 Trace 演示 */
    default void onTraceDetail(String step, Object detail) {
    }
}
