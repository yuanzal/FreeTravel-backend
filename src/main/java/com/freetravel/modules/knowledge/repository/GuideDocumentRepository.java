package com.freetravel.modules.knowledge.repository;

import com.freetravel.modules.knowledge.domain.GuideDocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GuideDocumentRepository extends JpaRepository<GuideDocumentEntity, String> {

    List<GuideDocumentEntity> findByDestinationIdOrderByUpdatedAtDesc(String destinationId);

    void deleteByDestinationIdAndDocumentId(String destinationId, String documentId);
}
