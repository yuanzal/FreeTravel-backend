package com.freetravel.modules.knowledge.port;

import com.freetravel.modules.knowledge.dto.KnowledgeDtos.WebSearchResult;

import java.util.List;

/**
 * CRAG 纠正步：向量库不足时由 AI 触发网络检索。
 */
public interface WebSearchPort {

    List<WebSearchResult> search(String query, int limit);
}
