package com.freetravel.modules.knowledge.integration;

import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.ChunkHit;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestDocumentRequest;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.RetrievalSource;
import com.freetravel.modules.knowledge.port.EmbeddingPort;
import com.freetravel.modules.knowledge.port.GuideIngestPort;
import com.freetravel.modules.knowledge.port.GuideSearchPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 测试 / mock 模式：内存向量 + 种子攻略，不依赖 Milvus。
 */
@Slf4j
@Component
@Primary
@RequiredArgsConstructor
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        name = "freetravel.knowledge.mock", havingValue = "true", matchIfMissing = true)
public class StubGuideAdapter implements GuideSearchPort, GuideIngestPort {

    private final EmbeddingPort embeddingPort;
    private final KnowledgeProperties properties;

    private record StoredChunk(
            String chunkId,
            String documentId,
            String destinationId,
            String title,
            String content,
            String url,
            int chunkIndex,
            float[] dense) {}

    private final Map<String, List<StoredChunk>> byDestination = new ConcurrentHashMap<>();

    @jakarta.annotation.PostConstruct
    void seedDemo() {
        if (!byDestination.isEmpty()) {
            return;
        }
        upsert(IngestDocumentRequest.builder()
                .destinationId("JPN")
                .documentId("stub-jpn-001")
                .title("日本自由行入门")
                .url("https://example.com/japan-guide")
                .markdown("""
                        日本签证：中国护照可申请单次/三年/五年旅游签，材料含护照、照片、行程与资产证明。
                        交通：JR Pass 适合跨城；城市内地铁一日券性价比高。
                        东京：浅草寺、上野公园、秋叶原适合 2-3 天；建议预留台场或六本木夜景。
                        """)
                .build());
        upsert(IngestDocumentRequest.builder()
                .destinationId("TYO")
                .documentId("stub-tyo-001")
                .title("东京 48 小时")
                .url("https://example.com/tokyo-48h")
                .markdown("""
                        Day1 浅草-晴空塔-隅田川；Day2 明治神宫-原宿-涩谷十字路口。
                        美食：筑地外市场早餐、一兰或本地拉面、居酒屋体验。
                        住宿：上野/新宿交通便利；提前 2 周订房更便宜。
                        """)
                .build());
        log.info("StubGuideAdapter seeded {} destinations", byDestination.size());
    }

    @Override
    public List<ChunkHit> hybridSearch(
            String destinationId,
            EmbeddingResult queryEmbedding,
            String questionText,
            int topK) {
        List<StoredChunk> pool = new ArrayList<>(byDestination.getOrDefault(destinationId, List.of()));
        // 国家级攻略也可命中城市问句（演示）
        if (destinationId.length() == 3) {
            pool.addAll(byDestination.getOrDefault("JPN", List.of()).stream()
                    .filter(c -> "JPN".equals(c.destinationId()))
                    .toList());
        }
        if (pool.isEmpty()) {
            return List.of();
        }
        float[] q = queryEmbedding.getDense();
        return pool.stream()
                .map(c -> {
                    double score = cosine(q, c.dense()) + keywordBoost(questionText, c.content());
                    return ChunkHit.builder()
                            .chunkId(c.chunkId())
                            .documentId(c.documentId())
                            .destinationId(c.destinationId())
                            .title(c.title())
                            .content(c.content())
                            .url(c.url())
                            .chunkIndex(c.chunkIndex())
                            .denseScore(score)
                            .fusedScore(score)
                            .source(RetrievalSource.STUB)
                            .build();
                })
                .sorted(Comparator.comparingDouble(ChunkHit::getFusedScore).reversed())
                .limit(topK)
                .collect(Collectors.toList());
    }

    @Override
    public boolean hasChunks(String destinationId) {
        return byDestination.containsKey(destinationId) && !byDestination.get(destinationId).isEmpty();
    }

    @Override
    public void upsert(IngestDocumentRequest request) {
        List<String> parts = splitChunks(request);
        List<StoredChunk> stored = new ArrayList<>();
        int idx = 0;
        for (String part : parts) {
            String chunkId = request.getDocumentId() + "#" + idx;
            EmbeddingResult emb = embeddingPort.embed(part);
            stored.add(new StoredChunk(
                    chunkId,
                    request.getDocumentId(),
                    request.getDestinationId(),
                    request.getTitle(),
                    part,
                    request.getUrl(),
                    idx,
                    emb.getDense()));
            idx++;
        }
        byDestination.put(request.getDestinationId(), stored);
    }

    @Override
    public void deleteDocument(String destinationId, String documentId) {
        byDestination.computeIfPresent(destinationId, (k, list) ->
                list.stream().filter(c -> !documentId.equals(c.documentId())).collect(Collectors.toCollection(ArrayList::new)));
    }

    private List<String> splitChunks(IngestDocumentRequest request) {
        if (request.getChunks() != null && !request.getChunks().isEmpty()) {
            return request.getChunks().stream().map(KnowledgeDtos.IngestChunk::getText).toList();
        }
        String md = request.getMarkdown() == null ? "" : request.getMarkdown().trim();
        if (md.isBlank()) {
            return List.of();
        }
        return List.of(md.split("\\n\\n+"));
    }

    private static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0;
        }
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) {
            return 0;
        }
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private static double keywordBoost(String question, String content) {
        if (question == null || content == null) {
            return 0;
        }
        String q = question.toLowerCase(Locale.ROOT);
        String c = content.toLowerCase(Locale.ROOT);
        int hits = 0;
        for (String token : q.split("\\s+")) {
            if (token.length() >= 2 && c.contains(token)) {
                hits++;
            }
        }
        return hits * 0.05;
    }
}
