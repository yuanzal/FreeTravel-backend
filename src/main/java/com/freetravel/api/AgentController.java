package com.freetravel.api;

import com.freetravel.common.api.Result;
import com.freetravel.common.web.ClientIpResolver;
import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.agent.service.AgentPlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.servlet.http.HttpServletRequest;

@Tag(name = "agent")
@RestController
@RequestMapping("/api/v1/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentPlanService agentPlanService;

    @Operation(summary = "创建规划任务")
    @PostMapping("/plan")
    public Result<AgentDtos.AgentTaskDTO> plan(
            Authentication authentication,
            HttpServletRequest httpRequest,
            @Valid @RequestBody AgentDtos.PlanRequest request) {
        return Result.ok(agentPlanService.createPlan(
                currentUserId(authentication),
                request,
                ClientIpResolver.resolve(httpRequest)));
    }

    @Operation(summary = "查询任务状态/结果")
    @GetMapping("/plan/{taskId}")
    public Result<AgentDtos.AgentTaskDTO> getPlan(@PathVariable String taskId) {
        return Result.ok(agentPlanService.getTask(taskId));
    }

    @Operation(summary = "SSE 进度流")
    @GetMapping(value = "/plan/{taskId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String taskId) {
        return agentPlanService.stream(taskId);
    }

    @Operation(summary = "HITL 重规划")
    @PostMapping("/replan")
    public Result<AgentDtos.AgentTaskDTO> replan(
            Authentication authentication,
            HttpServletRequest httpRequest,
            @Valid @RequestBody AgentDtos.ReplanRequest request) {
        return Result.ok(agentPlanService.replan(
                currentUserId(authentication),
                request,
                ClientIpResolver.resolve(httpRequest)));
    }

    @Operation(summary = "AI 建议（不写库，M9-F4）")
    @PostMapping("/suggest")
    public Result<AgentDtos.SuggestResponse> suggest(
            Authentication authentication,
            HttpServletRequest httpRequest,
            @Valid @RequestBody AgentDtos.SuggestRequest request) {
        return Result.ok(agentPlanService.suggest(
                currentUserId(authentication),
                request,
                ClientIpResolver.resolve(httpRequest)));
    }

    @Operation(summary = "AI 优化行程（轻量 SSE，M9-F5）")
    @PostMapping("/optimize")
    public Result<AgentDtos.AgentTaskDTO> optimize(
            Authentication authentication,
            HttpServletRequest httpRequest,
            @Valid @RequestBody AgentDtos.OptimizeRequest request) {
        return Result.ok(agentPlanService.optimize(
                currentUserId(authentication),
                request,
                ClientIpResolver.resolve(httpRequest)));
    }

    @Operation(summary = "Trace 查询")
    @GetMapping("/trace/{taskId}")
    public Result<AgentDtos.TraceView> trace(@PathVariable String taskId) {
        return Result.ok(agentPlanService.getTrace(taskId));
    }

    private Long currentUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long id)) {
            return null;
        }
        return id;
    }
}
