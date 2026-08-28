package com.freetravel.modules.knowledge.integration;

import com.freetravel.modules.knowledge.dto.KnowledgeDtos.RerankCandidate;
import com.freetravel.modules.knowledge.port.RerankPort;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 无 cross-encoder 服务时的轻量重排（测试 / 降级）。
 */
@Component
public class KeywordRerankAdapter implements RerankPort {

    @Override
    public List<RerankCandidate> rerank(String query, List<RerankCandidate> candidates, int topN) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        return candidates.stream()
                .sorted(Comparator.comparingDouble((RerankCandidate c) -> overlap(q, c.getText())).reversed())
                .limit(Math.max(1, topN))
                .toList();
    }

    private static double overlap(String q, String text) {
        if (text == null) {
            return 0;
        }
        String t = text.toLowerCase(Locale.ROOT);
        double score = 0;
        for (String token : q.split("\\W+")) {
            if (token.length() >= 2 && t.contains(token)) {
                score += 1;
            }
        }
        return score;
    }
}
