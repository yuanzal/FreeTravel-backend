package com.freetravel.modules.knowledge.port;

import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;

import java.util.List;

/**
 * BGE / Ollama 等 embedding 提供方。
 */
public interface EmbeddingPort {

    EmbeddingResult embed(String text);

    List<EmbeddingResult> embedBatch(List<String> texts);

    int denseDimension();

    boolean supportsSparse();
}
