package com.freetravel.modules.knowledge.port;

import com.freetravel.modules.knowledge.dto.KnowledgeDtos.ChunkHit;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;

import java.util.List;

/**
 * 向量库检索（Milvus 混合检索：dense + sparse）。
 */
public interface GuideSearchPort {

    /**
     * 混合检索：传入 query 的 dense/sparse 向量，按 destinationId 过滤。
     */
    List<ChunkHit> hybridSearch(
            String destinationId,
            EmbeddingResult queryEmbedding,
            String questionText,
            int topK);

    /** 当前 destination 是否已有入库 chunk */
    boolean hasChunks(String destinationId);
}
