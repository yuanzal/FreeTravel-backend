package com.freetravel.modules.knowledge.service;

import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.geo.dto.DestinationDTO;
import com.freetravel.modules.geo.port.GeoQueryPort;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.AskResponse;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.ChunkHit;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.Citation;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.RerankCandidate;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.RetrievalSource;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.WebSearchResult;
import com.freetravel.modules.knowledge.port.EmbeddingPort;
import com.freetravel.modules.knowledge.port.GuideSearchPort;
import com.freetravel.modules.knowledge.port.KnowledgeChatPort;
import com.freetravel.modules.knowledge.port.RerankPort;
import com.freetravel.modules.knowledge.port.WebSearchPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * CRAG 范式：Milvus 混合检索 → 相关性评估 → Web 纠正 → Cross-Encoder 重排 → LLM 生成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CragKnowledgeService {

    private final GuideSearchPort guideSearchPort;
    private final EmbeddingPort embeddingPort;
    private final RerankPort rerankPort;
    private final WebSearchPort webSearchPort;
    private final KnowledgeChatPort knowledgeChatPort;
    private final KnowledgeProperties properties;
    private final GeoQueryPort geoQueryPort;

    public AskResponse ask(String destinationId, String question) {
        String dest = destinationId.trim().toUpperCase(Locale.ROOT);
        String q = question.trim();
        KnowledgeProperties.Crag crag = properties.getCrag();

        EmbeddingResult queryEmb = embeddingPort.embed(q);
        List<ChunkHit> vectorHits = guideSearchPort.hybridSearch(
                dest, queryEmb, q, crag.getRetrieveTopK());

        boolean webCorrected = false;
        List<RerankCandidate> candidates = toCandidates(vectorHits);

        if (needsWebCorrection(vectorHits, crag)) {
            webCorrected = true;
            String place = resolvePlaceLabel(dest);
            String webQuery = buildWebQuery(place, q);
            log.info("CRAG web query dest={} place={} q={}", dest, place, webQuery);
            List<WebSearchResult> web = webSearchPort.search(webQuery, properties.getWebSearch().getMaxResults());
            for (WebSearchResult w : web) {
                String text = join(" ", w.getTitle(), w.getSnippet());
                candidates.add(RerankCandidate.builder()
                        .id("web:" + Math.abs(w.getUrl().hashCode()))
                        .text(text)
                        .source(RetrievalSource.WEB)
                        .build());
            }
            log.info("CRAG web correction triggered for {} (vectorHits={})", dest, vectorHits.size());
        }
        List<RerankCandidate> reranked = rerankPort.rerank(q, candidates, crag.getRerankTopK());
        RetrievalSource source = resolveSource(reranked, webCorrected);

        String context = buildContext(reranked);
        String system = """
                你是 FreeTravel 旅行攻略助手。仅根据「参考资料」回答，使用简体中文。
                若资料不足请明确说明，不要编造签证政策或票价。
                回答简洁分点，必要时提到「仅供参考，以官方为准」。
                """;
        String user = """
                目的地：%s（ID：%s）
                用户问题：%s

                参考资料：
                %s
                """.formatted(resolvePlaceLabel(dest), dest, q, context);
        String answer = knowledgeChatPort.answerWithContext(system, user);
        List<Citation> citations = buildCitations(reranked);

        return AskResponse.builder()
                .answer(answer)
                .citations(citations)
                .retrievalSource(source)
                .webCorrected(webCorrected)
                .model(knowledgeChatPort.providerName())
                .build();
    }

    /**
     * 搜索引擎不认内部 ID（如 CHN-XJ），必须用中文/英文地名。
     */
    private String resolvePlaceLabel(String destId) {
        return geoQueryPort.findById(destId)
                .map(this::formatPlace)
                .filter(s -> !s.isBlank())
                .orElse(destId);
    }

    private String formatPlace(DestinationDTO d) {
        String cn = d.getNameCn() == null ? "" : d.getNameCn().trim();
        String en = d.getNameEn() == null ? "" : d.getNameEn().trim();
        if (!cn.isBlank() && !en.isBlank() && !cn.equalsIgnoreCase(en)) {
            return cn + " " + en;
        }
        if (!cn.isBlank()) {
            return cn;
        }
        return en;
    }

    private static String buildWebQuery(String place, String question) {
        String q = question == null ? "" : question.trim();
        if (place == null || place.isBlank()) {
            return q;
        }
        if (!q.isBlank() && (q.contains(place) || place.contains(q))) {
            return place + " 旅游攻略";
        }
        return place + " 旅游攻略 " + q;
    }

    private boolean needsWebCorrection(List<ChunkHit> hits, KnowledgeProperties.Crag crag) {
        if (!crag.isWebFallback() || !properties.getWebSearch().isEnabled()) {
            return false;
        }
        if (hits.size() < crag.getMinChunks()) {
            return true;
        }
        double top = hits.stream().mapToDouble(ChunkHit::getFusedScore).max().orElse(0);
        return top < crag.getRelevanceThreshold();
    }

    private List<RerankCandidate> toCandidates(List<ChunkHit> hits) {
        List<RerankCandidate> list = new ArrayList<>();
        for (ChunkHit h : hits) {
            list.add(RerankCandidate.builder()
                    .id(h.getChunkId())
                    .text(join("\n", h.getTitle(), h.getContent()))
                    .chunk(h)
                    .source(h.getSource() != null ? h.getSource() : RetrievalSource.VECTOR)
                    .build());
        }
        return list;
    }

    private RetrievalSource resolveSource(List<RerankCandidate> reranked, boolean webCorrected) {
        if (properties.isMock()) {
            return RetrievalSource.STUB;
        }
        boolean hasVector = reranked.stream().anyMatch(c -> c.getSource() == RetrievalSource.VECTOR || c.getChunk() != null);
        boolean hasWeb = reranked.stream().anyMatch(c -> c.getSource() == RetrievalSource.WEB);
        if (hasVector && hasWeb) {
            return RetrievalSource.MIXED;
        }
        if (hasWeb || webCorrected) {
            return RetrievalSource.WEB;
        }
        return RetrievalSource.VECTOR;
    }

    private String buildContext(List<RerankCandidate> reranked) {
        if (reranked.isEmpty()) {
            return "（无检索到相关资料）";
        }
        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (RerankCandidate c : reranked) {
            sb.append("[").append(i++).append("] ");
            if (c.getChunk() != null && c.getChunk().getTitle() != null) {
                sb.append(c.getChunk().getTitle()).append("\n");
            }
            sb.append(c.getText()).append("\n\n");
        }
        return sb.toString().trim();
    }

    private List<Citation> buildCitations(List<RerankCandidate> reranked) {
        return reranked.stream().map(c -> {
            ChunkHit h = c.getChunk();
            if (h != null) {
                return Citation.builder()
                        .chunkId(h.getChunkId())
                        .documentId(h.getDocumentId())
                        .title(h.getTitle())
                        .excerpt(excerpt(h.getContent()))
                        .url(h.getUrl())
                        .score(h.getFusedScore())
                        .source(h.getSource())
                        .build();
            }
            return Citation.builder()
                    .title(excerpt(c.getText()))
                    .excerpt(excerpt(c.getText()))
                    .source(RetrievalSource.WEB)
                    .build();
        }).collect(Collectors.toList());
    }

    private static String excerpt(String text) {
        if (text == null) {
            return "";
        }
        String t = text.replaceAll("\\s+", " ").trim();
        return t.length() <= 160 ? t : t.substring(0, 157) + "…";
    }

    private static String join(String sep, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p != null && !p.isBlank()) {
                if (!sb.isEmpty()) {
                    sb.append(sep);
                }
                sb.append(p.trim());
            }
        }
        return sb.toString();
    }
}
