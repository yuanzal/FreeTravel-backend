package com.freetravel.modules.agent.domain;

public final class AgentTaskStatus {

    public static final String QUEUED = "QUEUED";
    public static final String RUNNING = "RUNNING";
    public static final String SUCCESS = "SUCCESS";
    public static final String DEGRADED = "DEGRADED";
    public static final String FAILED = "FAILED";
    public static final String CANCELLED = "CANCELLED";

    private AgentTaskStatus() {
    }
}
