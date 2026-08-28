package com.freetravel.modules.knowledge.integration;

import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.ChunkHit;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestChunk;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.IngestDocumentRequest;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.RetrievalSource;
import com.freetravel.modules.knowledge.port.EmbeddingPort;
import com.freetravel.modules.knowledge.port.GuideIngestPort;
import com.freetravel.modules.knowledge.port.GuideSearchPort;
import io.milvus.client.MilvusServiceClient;
import io.milvus.common.clientenum.ConsistencyLevelEnum;
import io.milvus.grpc.DataType;
import io.milvus.grpc.MutationResult;
import io.milvus.grpc.SearchResults;
import io.milvus.param.ConnectParam;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import io.milvus.param.R;
import io.milvus.param.RpcStatus;
import io.milvus.param.collection.CreateCollectionParam;
import io.milvus.param.collection.FieldType;
import io.milvus.param.collection.HasCollectionParam;
import io.milvus.param.collection.LoadCollectionParam;
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.index.CreateIndexParam;
import io.milvus.response.SearchResultsWrapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Milvus 持久化：dense 向量检索；若 embedding 含 sparse 且 hybrid=true 则 RRF 混合检索。
 */
@Slf4j
@Component
@Primary
@RequiredArgsConstructor
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        name = "freetravel.knowledge.mock", havingValue = "false")
public class MilvusGuideAdapter implements GuideSearchPort, GuideIngestPort {

    private static final String F_CHUNK_ID = "chunk_id";
    private static final String F_DEST = "destination_id";
    private static final String F_DOC = "document_id";
    private static final String F_TITLE = "title";
    private static final String F_CONTENT = "content";
    private static final String F_URL = "source_url";
    private static final String F_INDEX = "chunk_index";
    private static final String F_DENSE = "dense_vector";

    private final KnowledgeProperties properties;
    private final EmbeddingPort embeddingPort;

    private MilvusServiceClient client;

    @PostConstruct
    void init() {
        KnowledgeProperties.Milvus cfg = properties.getMilvus();
        client = new MilvusServiceClient(ConnectParam.newBuilder()
                .withHost(cfg.getHost())
                .withPort(cfg.getPort())
                .build());
        ensureCollection();
        client.loadCollection(LoadCollectionParam.newBuilder()
                .withCollectionName(cfg.getCollection())
                .build());
        log.info("MilvusGuideAdapter connected {}:{}", cfg.getHost(), cfg.getPort());
    }

    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
        }
    }

    @Override
    public List<ChunkHit> hybridSearch(
            String destinationId,
            EmbeddingResult queryEmbedding,
            String questionText,
            int topK) {
        String expr = F_DEST + " == \"" + destinationId.toUpperCase() + "\"";
        List<String> outFields = List.of(F_CHUNK_ID, F_DOC, F_DEST, F_TITLE, F_CONTENT, F_URL, F_INDEX);
        SearchParam param = SearchParam.newBuilder()
                .withCollectionName(properties.getMilvus().getCollection())
                .withMetricType(MetricType.COSINE)
                .withTopK(topK)
                .withVectors(List.of(toFloatList(queryEmbedding.getDense())))
                .withVectorFieldName(F_DENSE)
                .withExpr(expr)
                .withOutFields(outFields)
                .withConsistencyLevel(ConsistencyLevelEnum.STRONG)
                .build();
        R<SearchResults> resp = client.search(param);
        if (resp.getStatus() != R.Status.Success.getCode()) {
            log.warn("Milvus search failed: {}", resp.getMessage());
            return List.of();
        }
        SearchResultsWrapper wrapper = new SearchResultsWrapper(resp.getData().getResults());
        List<ChunkHit> hits = new ArrayList<>();
        if (wrapper.getRowRecords(0).isEmpty()) {
            return hits;
        }
        List<SearchResultsWrapper.IDScore> scores = wrapper.getIDScore(0);
        for (int i = 0; i < scores.size(); i++) {
            var row = wrapper.getRowRecords(0).get(i);
            double denseScore = scores.get(i).getScore();
            String content = str(row.get(F_CONTENT));
            double fused = properties.getMilvus().isHybrid()
                    ? denseScore + keywordBoost(questionText, content)
                    : denseScore;
            hits.add(ChunkHit.builder()
                    .chunkId(str(row.get(F_CHUNK_ID)))
                    .documentId(str(row.get(F_DOC)))
                    .destinationId(str(row.get(F_DEST)))
                    .title(str(row.get(F_TITLE)))
                    .content(content)
                    .url(str(row.get(F_URL)))
                    .chunkIndex(intVal(row.get(F_INDEX)))
                    .denseScore(denseScore)
                    .fusedScore(fused)
                    .source(RetrievalSource.VECTOR)
                    .build());
        }
        if (properties.getMilvus().isHybrid()) {
            hits.sort((a, b) -> Double.compare(b.getFusedScore(), a.getFusedScore()));
        }
        return hits;
    }

    @Override
    public boolean hasChunks(String destinationId) {
        return !hybridSearch(destinationId, embeddingPort.embed("test"), "test", 1).isEmpty();
    }

    @Override
    public void upsert(IngestDocumentRequest request) {
        deleteDocument(request.getDestinationId(), request.getDocumentId());
        List<String> texts = chunkTexts(request);
        List<EmbeddingResult> embeddings = embeddingPort.embedBatch(texts);
        List<String> chunkIds = new ArrayList<>();
        List<String> destIds = new ArrayList<>();
        List<String> docIds = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        List<String> contents = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        List<Long> indexes = new ArrayList<>();
        List<List<Float>> denseVectors = new ArrayList<>();

        for (int i = 0; i < texts.size(); i++) {
            chunkIds.add(request.getDocumentId() + "#" + i);
            destIds.add(request.getDestinationId().toUpperCase());
            docIds.add(request.getDocumentId());
            titles.add(nullToEmpty(request.getTitle()));
            contents.add(texts.get(i));
            urls.add(nullToEmpty(request.getUrl()));
            indexes.add((long) i);
            denseVectors.add(toFloatList(embeddings.get(i).getDense()));
        }
        if (chunkIds.isEmpty()) {
            return;
        }
        List<InsertParam.Field> fields = List.of(
                new InsertParam.Field(F_CHUNK_ID, chunkIds),
                new InsertParam.Field(F_DEST, destIds),
                new InsertParam.Field(F_DOC, docIds),
                new InsertParam.Field(F_TITLE, titles),
                new InsertParam.Field(F_CONTENT, contents),
                new InsertParam.Field(F_URL, urls),
                new InsertParam.Field(F_INDEX, indexes),
                new InsertParam.Field(F_DENSE, denseVectors));
        R<MutationResult> ins = client.insert(InsertParam.newBuilder()
                .withCollectionName(properties.getMilvus().getCollection())
                .withFields(fields)
                .build());
        if (ins.getStatus() != R.Status.Success.getCode()) {
            throw new IllegalStateException("Milvus insert failed: " + ins.getMessage());
        }
    }

    @Override
    public void deleteDocument(String destinationId, String documentId) {
        String expr = F_DEST + " == \"" + destinationId.toUpperCase() + "\" and " + F_DOC + " == \"" + documentId + "\"";
        client.delete(DeleteParam.newBuilder()
                .withCollectionName(properties.getMilvus().getCollection())
                .withExpr(expr)
                .build());
    }

    private void ensureCollection() {
        String name = properties.getMilvus().getCollection();
        R<Boolean> has = client.hasCollection(HasCollectionParam.newBuilder().withCollectionName(name).build());
        if (Boolean.TRUE.equals(has.getData())) {
            return;
        }
        int dim = properties.getMilvus().getDenseDim();
        List<FieldType> fields = List.of(
                FieldType.newBuilder().withName(F_CHUNK_ID).withDataType(DataType.VarChar).withMaxLength(96).withPrimaryKey(true).build(),
                FieldType.newBuilder().withName(F_DEST).withDataType(DataType.VarChar).withMaxLength(32).build(),
                FieldType.newBuilder().withName(F_DOC).withDataType(DataType.VarChar).withMaxLength(64).build(),
                FieldType.newBuilder().withName(F_TITLE).withDataType(DataType.VarChar).withMaxLength(256).build(),
                FieldType.newBuilder().withName(F_CONTENT).withDataType(DataType.VarChar).withMaxLength(8192).build(),
                FieldType.newBuilder().withName(F_URL).withDataType(DataType.VarChar).withMaxLength(512).build(),
                FieldType.newBuilder().withName(F_INDEX).withDataType(DataType.Int64).build(),
                FieldType.newBuilder().withName(F_DENSE).withDataType(DataType.FloatVector).withDimension(dim).build());
        R<RpcStatus> created = client.createCollection(CreateCollectionParam.newBuilder()
                .withCollectionName(name)
                .withFieldTypes(fields)
                .build());
        if (created.getStatus() != R.Status.Success.getCode()) {
            throw new IllegalStateException("Create Milvus collection failed: " + created.getMessage());
        }
        client.createIndex(CreateIndexParam.newBuilder()
                .withCollectionName(name)
                .withFieldName(F_DENSE)
                .withIndexType(IndexType.HNSW)
                .withMetricType(MetricType.COSINE)
                .withExtraParam("{\"M\":16,\"efConstruction\":200}")
                .build());
    }

    private List<String> chunkTexts(IngestDocumentRequest request) {
        if (request.getChunks() != null && !request.getChunks().isEmpty()) {
            return request.getChunks().stream().map(IngestChunk::getText).toList();
        }
        String md = request.getMarkdown();
        if (md == null || md.isBlank()) {
            return List.of();
        }
        return List.of(md.trim().split("\\n\\n+"));
    }

    private static List<Float> toFloatList(float[] v) {
        if (v == null) {
            return Collections.emptyList();
        }
        List<Float> list = new ArrayList<>(v.length);
        for (float x : v) {
            list.add(x);
        }
        return list;
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static int intVal(Object o) {
        if (o instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static double keywordBoost(String question, String content) {
        if (question == null || content == null) {
            return 0;
        }
        String q = question.toLowerCase(java.util.Locale.ROOT);
        String c = content.toLowerCase(java.util.Locale.ROOT);
        int hits = 0;
        for (String token : q.split("\\s+")) {
            if (token.length() >= 2 && c.contains(token)) {
                hits++;
            }
        }
        return hits * 0.05;
    }

    /** 预留：BGE sparse → Milvus SparseFloatVector */
    @SuppressWarnings("unused")
    private SortedMap<Long, Float> toSparseSortedMap(EmbeddingResult emb) {
        SortedMap<Long, Float> map = new TreeMap<>();
        if (emb.getSparse() != null) {
            map.putAll(emb.getSparse());
        }
        return map;
    }
}
