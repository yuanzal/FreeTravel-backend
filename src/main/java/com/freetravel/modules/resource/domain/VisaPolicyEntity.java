package com.freetravel.modules.resource.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "visa_policy",
        uniqueConstraints = @UniqueConstraint(columnNames = {"passport_country", "destination_id"}))
public class VisaPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "passport_country", nullable = false, length = 8)
    private String passportCountry;

    @Column(name = "destination_id", nullable = false, length = 16)
    private String destinationId;

    @Column(nullable = false, length = 32)
    private String policyType;

    private Integer difficultyLevel;

    private Integer processingDays;

    @Column(length = 512)
    private String briefRequirement;
}
