package com.freetravel.modules.agent.limit;

import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.config.AgentProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Agent 限流：按 userId（已登录）或 IP（游客）计数，超限抛 42900。
 * MVP 使用进程内固定窗口；启用 Redis 后可替换为分布式实现。
 */
@Service
@RequiredArgsConstructor
public class AgentRateLimitService {

    private final AgentProperties properties;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public void checkPlanAllowed(Long userId, String clientIp) {
        check("plan", userId, clientIp, properties.getRateLimit().getPlanMaxPerWindow());
    }

    public void checkReplanAllowed(Long userId, String clientIp) {
        check("replan", userId, clientIp, properties.getRateLimit().getReplanMaxPerWindow());
    }

    private void check(String action, Long userId, String clientIp, int maxPerWindow) {
        AgentProperties.RateLimit cfg = properties.getRateLimit();
        if (!cfg.isEnabled()) {
            return;
        }
        String subject = userId != null ? "user:" + userId : "ip:" + normalizeIp(clientIp);
        String key = action + ":" + subject;
        Duration window = Duration.ofMinutes(Math.max(1, cfg.getWindowMinutes()));
        if (!tryAcquire(key, maxPerWindow, window)) {
            throw new BusinessException(ErrorCode.RATE_LIMITED);
        }
    }

    boolean tryAcquire(String key, int maxRequests, Duration window) {
        long now = System.currentTimeMillis();
        WindowCounter counter = counters.computeIfAbsent(key, k -> new WindowCounter(now, 0));
        synchronized (counter) {
            if (now - counter.windowStartMs >= window.toMillis()) {
                counter.windowStartMs = now;
                counter.count = 0;
            }
            if (counter.count >= maxRequests) {
                return false;
            }
            counter.count++;
            return true;
        }
    }

    public void reset() {
        counters.clear();
    }

    private String normalizeIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return "unknown";
        }
        return clientIp.trim();
    }

    private static final class WindowCounter {
        private long windowStartMs;
        private int count;

        private WindowCounter(long windowStartMs, int count) {
            this.windowStartMs = windowStartMs;
            this.count = count;
        }
    }
}
