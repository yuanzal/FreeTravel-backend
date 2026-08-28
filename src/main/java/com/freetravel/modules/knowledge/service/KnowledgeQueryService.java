package com.freetravel.modules.knowledge.service;

import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.knowledge.domain.GuideDocumentEntity;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.AskRequest;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.AskResponse;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.GuideBrief;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestDocumentRequest;
import com.freetravel.modules.knowledge.port.GuideIngestPort;
import com.freetravel.modules.knowledge.repository.GuideDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class KnowledgeQueryService {

    private final CragKnowledgeService cragKnowledgeService;
    private final GuideIngestPort guideIngestPort;
    private final GuideDocumentRepository guideDocumentRepository;

    public AskResponse ask(AskRequest request) {
        if (request.getDestinationId() == null || request.getDestinationId().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "destinationId 不能为空");
        }
        if (request.getQuestion() == null || request.getQuestion().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "question 不能为空");
        }
        return cragKnowledgeService.ask(request.getDestinationId(), request.getQuestion());
    }

    public List<GuideBrief> listGuides(String destinationId) {
        String dest = destinationId.trim().toUpperCase();
        return guideDocumentRepository.findByDestinationIdOrderByUpdatedAtDesc(dest).stream()
                .map(this::toBrief)
                .toList();
    }

    @Transactional
    public void upsertGuide(IngestDocumentRequest request) {
        guideIngestPort.upsert(request);
        GuideDocumentEntity doc = guideDocumentRepository.findById(request.getDocumentId())
                .orElse(new GuideDocumentEntity());
        doc.setDocumentId(request.getDocumentId());
        doc.setDestinationId(request.getDestinationId().toUpperCase());
        doc.setTitle(request.getTitle());
        doc.setSourceUrl(request.getUrl());
        int chunks = request.getChunks() != null ? request.getChunks().size()
                : (request.getMarkdown() == null ? 0 : request.getMarkdown().split("\\n\\n+").length);
        doc.setChunkCount(Math.max(chunks, 1));
        doc.setUpdatedAt(Instant.now());
        guideDocumentRepository.save(doc);
    }

    @Transactional
    public void deleteGuide(String destinationId, String documentId) {
        guideIngestPort.deleteDocument(destinationId.toUpperCase(), documentId);
        guideDocumentRepository.deleteByDestinationIdAndDocumentId(destinationId.toUpperCase(), documentId);
    }

    private GuideBrief toBrief(GuideDocumentEntity e) {
        return GuideBrief.builder()
                .documentId(e.getDocumentId())
                .destinationId(e.getDestinationId())
                .title(e.getTitle())
                .url(e.getSourceUrl())
                .updatedAt(e.getUpdatedAt())
                .chunkCount(e.getChunkCount())
                .build();
    }
}
