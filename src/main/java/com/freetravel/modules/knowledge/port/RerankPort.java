package com.freetravel.modules.knowledge.port;

import com.freetravel.modules.knowledge.dto.KnowledgeDtos.RerankCandidate;

import java.util.List;

/**
 * Cross-encoder 重排序。
 */
public interface RerankPort {

    List<RerankCandidate> rerank(String query, List<RerankCandidate> candidates, int topN);
}
