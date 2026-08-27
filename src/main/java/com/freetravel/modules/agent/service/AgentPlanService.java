package com.freetravel.modules.agent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.AgentTaskErrors;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.agent.AgentPromptVersions;
import com.freetravel.modules.agent.domain.AgentTaskEntity;
import com.freetravel.modules.agent.domain.AgentTaskStatus;
import com.freetravel.modules.agent.domain.AgentTraceEventEntity;
import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.agent.llm.LlmPort;
import com.freetravel.modules.agent.limit.AgentRateLimitService;
import com.freetravel.modules.agent.limit.AgentTokenBudgetService;
import com.freetravel.modules.agent.pipeline.AgentPipeline;
import com.freetravel.modules.agent.pipeline.PipelineStepListener;
import com.freetravel.modules.agent.repository.AgentTaskRepository;
import com.freetravel.modules.agent.repository.AgentTraceEventRepository;
import com.freetravel.modules.agent.tool.PoiSearchTool;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.itinerary.port.ItineraryPort;
import com.freetravel.modules.resource.dto.ResourceDtos;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

@Slf4j
@Service
public class AgentPlanService {

    private final AgentTaskRepository taskRepository;
    private final AgentTraceEventRepository traceRepository;
    private final AgentPipeline agentPipeline;
    private final ItineraryPort itineraryPort;
    private final ObjectMapper objectMapper;
    private final Executor agentExecutor;
    private final AgentRateLimitService rateLimitService;
    private final PlanRequestEnricher planRequestEnricher;
    private final AgentTokenBudgetService tokenBudgetService;
    private final PlanDestinationValidator planDestinationValidator;
    private final LlmPort llmPort;
    private final PoiSearchTool poiSearchTool;

    private final Map<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public AgentPlanService(
            AgentTaskRepository taskRepository,
            AgentTraceEventRepository traceRepository,
            AgentPipeline agentPipeline,
            ItineraryPort itineraryPort,
            ObjectMapper objectMapper,
            @Qualifier("agentExecutor") Executor agentExecutor,
            AgentRateLimitService rateLimitService,
            PlanRequestEnricher planRequestEnricher,
            AgentTokenBudgetService tokenBudgetService,
            PlanDestinationValidator planDestinationValidator,
            LlmPort llmPort,
            PoiSearchTool poiSearchTool) {
        this.taskRepository = taskRepository;
        this.traceRepository = traceRepository;
        this.agentPipeline = agentPipeline;
        this.itineraryPort = itineraryPort;
        this.objectMapper = objectMapper;
        this.agentExecutor = agentExecutor;
        this.rateLimitService = rateLimitService;
        this.planRequestEnricher = planRequestEnricher;
        this.tokenBudgetService = tokenBudgetService;
        this.planDestinationValidator = planDestinationValidator;
        this.llmPort = llmPort;
        this.poiSearchTool = poiSearchTool;
    }

    @Transactional
    public AgentDtos.AgentTaskDTO createPlan(Long userId, AgentDtos.PlanRequest request, String clientIp) {
        rateLimitService.checkPlanAllowed(userId, clientIp);
        return enqueuePlan(userId, request);
    }

    private AgentDtos.AgentTaskDTO enqueuePlan(Long userId, AgentDtos.PlanRequest request) {
        request = planRequestEnricher.enrich(userId, request);
        planDestinationValidator.validate(request.getDestinations());
        AgentTaskEntity task = new AgentTaskEntity();
        task.setId("tsk_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        task.setStatus(AgentTaskStatus.QUEUED);
        task.setConversationId(request.getConversationId() != null
                ? request.getConversationId()
                : "c_" + UUID.randomUUID().toString().substring(0, 8));
        task.setUserId(userId);
        try {
            task.setRequestJson(objectMapper.writeValueAsString(request));
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请求体无效");
        }
        taskRepository.save(task);
        String taskId = task.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    agentExecutor.execute(() -> runPipeline(taskId));
                }
            });
        } else {
            agentExecutor.execute(() -> runPipeline(taskId));
        }
        return toDto(task);
    }

    @Transactional
    public AgentDtos.AgentTaskDTO replan(Long userId, AgentDtos.ReplanRequest request, String clientIp) {
        rateLimitService.checkReplanAllowed(userId, clientIp);
        RouteDTO source = itineraryPort.findById(request.getSourceRouteId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "源行程不存在"));
        if (request.getVersion() != null && !request.getVersion().equals(source.getVersion())) {
            throw new BusinessException(ErrorCode.CONFLICT, "行程版本冲突，请刷新后重试");
        }
        AgentDtos.PlanRequest planRequest = new AgentDtos.PlanRequest();
        planRequest.setDestinations(deriveDestinations(source));
        planRequest.setDays(source.getDays() != null ? source.getDays().size() : 1);
        planRequest.setUserPrompt(request.getUserPrompt());
        planRequest.setPassportCountry("CHN");
        planRequest.setSourceRouteId(request.getSourceRouteId());
        planRequest.setLockedNodeIds(request.getLockedNodeIds());
        planRequest.setReplanDayIndex(request.getReplanDayIndex());
        planRequest.setSourceVersion(request.getVersion() != null ? request.getVersion() : source.getVersion());
        return enqueuePlan(userId, planRequest);
    }

    @Transactional
    public AgentDtos.SuggestResponse suggest(Long userId, AgentDtos.SuggestRequest request, String clientIp) {
        rateLimitService.checkPlanAllowed(userId, clientIp);
        RouteDTO route = itineraryPort.findById(request.getRouteId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        List<ResourceDtos.PoiDetail> candidates = collectSuggestCandidates(route, request.getDayIndex());
        List<AgentDtos.SuggestionItem> suggestions = llmPort.suggest(
                route, request.getDayIndex(), request.getUserPrompt(), candidates);
        if (suggestions.size() > 5) {
            suggestions = suggestions.subList(0, 5);
        }

        AgentTaskEntity task = new AgentTaskEntity();
        task.setId("tsk_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        task.setStatus(AgentTaskStatus.SUCCESS);
        task.setConversationId("c_suggest");
        task.setUserId(userId);
        task.setRouteId(route.getRouteId());
        try {
            task.setRequestJson(objectMapper.writeValueAsString(request));
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请求体无效");
        }
        taskRepository.save(task);
        appendTrace(task.getId(), "suggest", "detail", writeJson(Map.of(
                "promptVersion", AgentPromptVersions.SUGGEST_V1,
                "count", suggestions.size())));

        AgentDtos.SuggestResponse response = new AgentDtos.SuggestResponse();
        response.setPromptVersion(AgentPromptVersions.SUGGEST_V1);
        response.setTaskId(task.getId());
        response.setSuggestions(suggestions);
        return response;
    }

    @Transactional
    public AgentDtos.AgentTaskDTO optimize(Long userId, AgentDtos.OptimizeRequest request, String clientIp) {
        rateLimitService.checkReplanAllowed(userId, clientIp);
        RouteDTO source = itineraryPort.findById(request.getRouteId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "行程不存在"));
        if (request.getVersion() != null && !request.getVersion().equals(source.getVersion())) {
            throw new BusinessException(ErrorCode.CONFLICT, "行程版本冲突，请刷新后重试");
        }
        AgentDtos.PlanRequest planRequest = new AgentDtos.PlanRequest();
        planRequest.setDestinations(deriveDestinations(source));
        planRequest.setDays(source.getDays() != null ? source.getDays().size() : 1);
        planRequest.setUserPrompt(request.getUserPrompt());
        planRequest.setPassportCountry("CHN");
        planRequest.setSourceRouteId(request.getRouteId());
        planRequest.setLockedNodeIds(request.getLockedNodeIds());
        planRequest.setReplanDayIndex(request.getDayIndex());
        planRequest.setSourceVersion(request.getVersion() != null ? request.getVersion() : source.getVersion());
        planRequest.setMode(AgentPromptVersions.MODE_OPTIMIZE);
        planRequest.setSkipResearch(true);
        return enqueuePlan(userId, planRequest);
    }

    private List<ResourceDtos.PoiDetail> collectSuggestCandidates(RouteDTO route, Integer dayIndex) {
        Set<String> used = new LinkedHashSet<>();
        Set<String> cityIds = new LinkedHashSet<>();
        if (route.getDays() != null) {
            for (RouteDTO.DayPlan day : route.getDays()) {
                if (day.getNodes() != null) {
                    for (RouteDTO.Node node : day.getNodes()) {
                        if (node.getPoiId() != null) {
                            used.add(node.getPoiId());
                        }
                    }
                }
                boolean relevant = dayIndex == null || dayIndex.equals(day.getDayIndex());
                if (relevant && day.getCityId() != null && !day.getCityId().isBlank()) {
                    cityIds.add(day.getCityId());
                }
            }
        }
        List<ResourceDtos.PoiDetail> candidates = new ArrayList<>();
        for (String cityId : cityIds) {
            for (ResourceDtos.PoiBrief brief : poiSearchTool.poiSearch(cityId, null, 20)) {
                if (used.contains(brief.getPoiId())) {
                    continue;
                }
                poiSearchTool.findById(brief.getPoiId()).ifPresent(candidates::add);
            }
        }
        return candidates;
    }

    private List<String> deriveDestinations(RouteDTO route) {
        if (route.getDays() == null || route.getDays().isEmpty()) {
            return List.of("PAR");
        }
        List<String> cities = route.getDays().stream()
                .map(RouteDTO.DayPlan::getCityId)
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .toList();
        if (cities.isEmpty()) {
            return List.of("PAR");
        }
        return cities;
    }

    @Transactional(readOnly = true)
    public AgentDtos.AgentTaskDTO getTask(String taskId) {
        return toDto(requireTask(taskId));
    }

    @Transactional(readOnly = true)
    public AgentDtos.TraceView getTrace(String taskId) {
        AgentTaskEntity task = requireTask(taskId);
        AgentDtos.TraceView view = new AgentDtos.TraceView();
        view.setTaskId(taskId);
        view.setStatus(task.getStatus());
        view.setRouteId(task.getRouteId());
        view.setCreatedAt(task.getCreatedAt().toString());
        List<Map<String, Object>> events = new ArrayList<>();
        for (AgentTraceEventEntity e : traceRepository.findByTaskIdOrderByCreatedAtAsc(taskId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("step", e.getStep());
            m.put("eventType", e.getEventType());
            m.put("payload", e.getPayloadJson());
            m.put("at", e.getCreatedAt().toString());
            events.add(m);
        }
        view.setEvents(events);
        view.setEventCount(events.size());
        return view;
    }

    public SseEmitter stream(String taskId) {
        AgentTaskEntity task = requireTask(taskId);
        SseEmitter emitter = new SseEmitter(0L);
        emitters.computeIfAbsent(taskId, k -> Collections.synchronizedList(new ArrayList<>())).add(emitter);
        emitter.onCompletion(() -> removeEmitter(taskId, emitter));
        emitter.onTimeout(() -> removeEmitter(taskId, emitter));

        try {
            replayTraceSteps(taskId, emitter);
            if (isTerminal(task.getStatus())) {
                sendTerminalSnapshot(task, emitter);
                emitter.complete();
                removeEmitter(taskId, emitter);
            }
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
        return emitter;
    }

    public void runPipeline(String taskId) {
        AgentTaskEntity task = taskRepository.findById(taskId).orElse(null);
        if (task == null) {
            return;
        }
        try {
            task.setStatus(AgentTaskStatus.RUNNING);
            taskRepository.save(task);
            tokenBudgetService.startTask(taskId);

            AgentDtos.PlanRequest request = objectMapper.readValue(task.getRequestJson(), AgentDtos.PlanRequest.class);
            PipelineStepListener listener = new PipelineStepListener() {
                @Override
                public void onStep(String phase, String status) {
                    Map<String, String> payload = Map.of("phase", phase, "status", status);
                    appendTrace(taskId, phase, "step", writeJson(payload));
                    emit(taskId, "step", payload);
                }

                @Override
                public void onPartial(RouteDTO draft) {
                    appendTrace(taskId, "pipeline", "partial", "{\"title\":\"" + draft.getTitle() + "\"}");
                    emit(taskId, "partial", draft);
                }

                @Override
                public void onTraceDetail(String step, Object detail) {
                    appendTrace(taskId, step, "detail", writeJson(detail));
                }

                @Override
                public void onHint(String message) {
                    appendTrace(taskId, "pipeline", "hint", writeJson(Map.of("message", message)));
                    emit(taskId, "hint", Map.of("message", message));
                }
            };

            RouteDTO route = agentPipeline.run(taskId, request, listener);
            if (AgentPromptVersions.MODE_OPTIMIZE.equalsIgnoreCase(request.getMode())) {
                route.setPromptVersion(AgentPromptVersions.OPTIMIZE_V1);
            }
            if (request.getSourceRouteId() != null && !request.getSourceRouteId().isBlank()) {
                int expectedVersion = request.getSourceVersion() != null
                        ? request.getSourceVersion()
                        : itineraryPort.findById(request.getSourceRouteId())
                                .map(RouteDTO::getVersion)
                                .orElse(1);
                route = itineraryPort.updateReplanResult(
                        request.getSourceRouteId(), expectedVersion, route, taskId);
            } else {
                route = itineraryPort.saveDraft(taskId, route);
            }

            task.setRouteId(route.getRouteId());
            task.setEnrichmentStatus(route.getEnrichmentStatus());
            task.setStatus("DEGRADED".equals(route.getEnrichmentStatus())
                    ? AgentTaskStatus.DEGRADED
                    : AgentTaskStatus.SUCCESS);
            taskRepository.save(task);
            appendTrace(taskId, "pipeline", "done", "{\"routeId\":\"" + route.getRouteId() + "\"}");
            appendTrace(taskId, "pipeline", "tokens", "{\"used\":" + tokenBudgetService.usage(taskId) + "}");
            emit(taskId, "partial", route);
            emit(taskId, "done", toDto(task));
            completeEmitters(taskId);
        } catch (Exception ex) {
            log.error("Agent pipeline failed taskId={}", taskId, ex);
            task.setStatus(AgentTaskStatus.FAILED);
            ErrorCode errorCode = AgentTaskErrors.resolveCode(ex);
            task.setErrorCode(AgentTaskErrors.codeOf(errorCode));
            task.setErrorMessage(AgentTaskErrors.messageFor(ex));
            taskRepository.save(task);
            appendTrace(taskId, "pipeline", "failed", "{\"message\":\"" + ex.getMessage() + "\"}");
            emit(taskId, "done", toDto(task));
            completeEmitters(taskId);
        } finally {
            tokenBudgetService.finishTask(taskId);
        }
    }

    private void replayTraceSteps(String taskId, SseEmitter emitter) throws IOException {
        for (AgentTraceEventEntity e : traceRepository.findByTaskIdOrderByCreatedAtAsc(taskId)) {
            if (!"step".equals(e.getEventType())) {
                continue;
            }
            try {
                @SuppressWarnings("unchecked")
                Map<String, String> payload = objectMapper.readValue(e.getPayloadJson(), Map.class);
                emitter.send(SseEmitter.event().name("step").data(payload));
            } catch (Exception ex) {
                log.debug("skip trace replay taskId={} step={}", taskId, e.getStep());
            }
        }
    }

    private void sendTerminalSnapshot(AgentTaskEntity task, SseEmitter emitter) throws IOException {
        if (task.getRouteId() != null) {
            itineraryPort.findById(task.getRouteId()).ifPresent(route -> {
                try {
                    emitter.send(SseEmitter.event().name("partial").data(route));
                } catch (IOException e) {
                    log.debug("partial replay failed taskId={}", task.getId());
                }
            });
        }
        emitter.send(SseEmitter.event().name("done").data(toDto(task)));
    }

    private boolean isTerminal(String status) {
        return AgentTaskStatus.SUCCESS.equals(status)
                || AgentTaskStatus.DEGRADED.equals(status)
                || AgentTaskStatus.FAILED.equals(status)
                || AgentTaskStatus.CANCELLED.equals(status);
    }

    private AgentTaskEntity requireTask(String taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
    }

    private void appendTrace(String taskId, String step, String type, String payload) {
        AgentTraceEventEntity e = new AgentTraceEventEntity();
        e.setTaskId(taskId);
        e.setStep(step);
        e.setEventType(type);
        e.setPayloadJson(payload);
        traceRepository.save(e);
    }

    private void emit(String taskId, String event, Object data) {
        List<SseEmitter> list = emitters.getOrDefault(taskId, List.of());
        for (SseEmitter emitter : List.copyOf(list)) {
            try {
                emitter.send(SseEmitter.event().name(event).data(data));
            } catch (IOException e) {
                removeEmitter(taskId, emitter);
            }
        }
    }

    private void completeEmitters(String taskId) {
        List<SseEmitter> list = emitters.remove(taskId);
        if (list != null) {
            list.forEach(SseEmitter::complete);
        }
    }

    private void removeEmitter(String taskId, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(taskId);
        if (list != null) {
            list.remove(emitter);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private AgentDtos.AgentTaskDTO toDto(AgentTaskEntity e) {
        AgentDtos.AgentTaskDTO dto = new AgentDtos.AgentTaskDTO();
        dto.setTaskId(e.getId());
        dto.setStatus(e.getStatus());
        dto.setConversationId(e.getConversationId());
        dto.setRouteId(e.getRouteId());
        dto.setEnrichmentStatus(e.getEnrichmentStatus());
        dto.setErrorCode(e.getErrorCode());
        dto.setErrorMessage(e.getErrorMessage());
        return dto;
    }
}
