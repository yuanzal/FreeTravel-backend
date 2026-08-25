package com.freetravel.modules.agent.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(name = "agent_task")
public class AgentTaskEntity {

    @Id
    @Column(length = 32)
    private String id;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(length = 32)
    private String conversationId;

    private Long userId;

    @Column(columnDefinition = "TEXT")
    private String requestJson;

    @Column(length = 32)
    private String routeId;

    @Column(length = 16)
    private String enrichmentStatus;

    @Column(length = 32)
    private String errorCode;

    @Column(length = 512)
    private String errorMessage;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
