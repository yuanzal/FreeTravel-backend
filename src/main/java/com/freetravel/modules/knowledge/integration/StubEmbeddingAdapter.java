package com.freetravel.modules.knowledge.integration;

import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.EmbeddingResult;
import com.freetravel.modules.knowledge.port.EmbeddingPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 无外部服务时的确定性 embedding（测试用）。维度与 {@link KnowledgeProperties.Milvus #denseDim} 对齐。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StubEmbeddingAdapter implements EmbeddingPort {

    private final KnowledgeProperties properties;

    @Override
    public EmbeddingResult embed(String text) {
        return build(text);
    }

    @Override
    public List<EmbeddingResult> embedBatch(List<String> texts) {
        return texts.stream().map(this::build).toList();
    }

    @Override
    public int denseDimension() {
        return properties.getMilvus().getDenseDim();
    }

    @Override
    public boolean supportsSparse() {
        return true;
    }

    private EmbeddingResult build(String text) {
        int dim = denseDimension();
        float[] dense = new float[dim];
        byte[] bytes = (text == null ? "" : text).getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < bytes.length; i++) {
            dense[i % dim] += (bytes[i] % 17) / 17f;
        }
        normalize(dense);
        Map<Long, Float> sparse = new HashMap<>();
        String[] tokens = (text == null ? "" : text).toLowerCase(Locale.ROOT).split("\\W+");
        for (int i = 0; i < tokens.length; i++) {
            if (tokens[i].length() < 2) {
                continue;
            }
            long id = Math.abs(tokens[i].hashCode()) % 100_000L;
            sparse.merge(id, 1.0f, Float::sum);
        }
        return EmbeddingResult.builder().dense(dense).sparse(sparse).build();
    }

    private static void normalize(float[] v) {
        double sum = 0;
        for (float x : v) {
            sum += x * x;
        }
        if (sum == 0) {
            return;
        }
        double norm = Math.sqrt(sum);
        for (int i = 0; i < v.length; i++) {
            v[i] = (float) (v[i] / norm);
        }
    }
}
