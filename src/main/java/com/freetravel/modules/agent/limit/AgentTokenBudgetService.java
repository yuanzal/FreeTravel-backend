package com.freetravel.modules.agent.limit;

import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.config.AgentProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * M3-F6：单任务 Token 预算（Stub 估算 / 真 LLM usage 累加），超限 42900。
 */
@Service
@RequiredArgsConstructor
public class AgentTokenBudgetService {

    private final AgentProperties properties;
    private final Map<String, AtomicInteger> taskTokens = new ConcurrentHashMap<>();

    public void startTask(String taskId) {
        taskTokens.put(taskId, new AtomicInteger(0));
    }

    public void record(String taskId, int tokens) {
        if (taskId == null || tokens <= 0) {
            return;
        }
        AtomicInteger counter = taskTokens.computeIfAbsent(taskId, k -> new AtomicInteger(0));
        int total = counter.addAndGet(tokens);
        int max = properties.getRateLimit().getMaxTokensPerTask();
        if (max > 0 && total > max) {
            throw new BusinessException(ErrorCode.RATE_LIMITED, "Token 预算已用尽");
        }
    }

    public int usage(String taskId) {
        AtomicInteger counter = taskTokens.get(taskId);
        return counter != null ? counter.get() : 0;
    }

    public void finishTask(String taskId) {
        taskTokens.remove(taskId);
    }

    public void reset() {
        taskTokens.clear();
    }
}
