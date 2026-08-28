package com.freetravel.modules.knowledge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "guide_document")
@Getter
@Setter
public class GuideDocumentEntity {

    @Id
    @Column(length = 64)
    private String documentId;

    @Column(length = 32, nullable = false)
    private String destinationId;

    @Column(length = 256)
    private String title;

    @Column(length = 512)
    private String sourceUrl;

    @Column(nullable = false)
    private int chunkCount;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();
}
