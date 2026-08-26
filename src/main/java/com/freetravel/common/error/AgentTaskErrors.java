package com.freetravel.common.error;

/**
 * M6-F1：Agent 任务失败时的业务码与可读文案，与 {@link ErrorCode} 及前端 errorCode.ts 对齐。
 */
public final class AgentTaskErrors {

    private AgentTaskErrors() {
    }

    public static String codeOf(ErrorCode errorCode) {
        return String.valueOf(errorCode.getCode());
    }

    public static String messageFor(Throwable ex) {
        if (ex instanceof BusinessException be) {
            return be.getMessage();
        }
        String raw = ex.getMessage();
        if (raw == null || raw.isBlank()) {
            return ErrorCode.AGENT_FAILED.getMessage();
        }
        if (raw.contains("no grounded poiId")) {
            return "所选目的地暂无可用景点数据，请改选法国/瑞士后重试";
        }
        if (raw.startsWith("Critic failed:")) {
            return "行程质量检查未通过，请调整天数或约束后重试";
        }
        return raw.length() > 200 ? raw.substring(0, 200) + "…" : raw;
    }

    public static ErrorCode resolveCode(Throwable ex) {
        if (ex instanceof BusinessException be) {
            return be.getErrorCode();
        }
        return ErrorCode.AGENT_FAILED;
    }
}
