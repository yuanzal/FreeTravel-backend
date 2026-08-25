package com.freetravel.modules.itinerary.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(name = "travel_route")
public class TravelRouteEntity {

    @Id
    @Column(length = 32)
    private String id;

    private Long userId;

    @Column(nullable = false)
    private Integer version = 1;

    @Column(length = 128)
    private String title;

    /** 完整 RouteDTO JSON（库表为 JSON） */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(length = 32)
    private String agentTaskId;

    @Column(length = 32)
    private String generatedBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
