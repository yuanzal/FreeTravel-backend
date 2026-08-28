package com.freetravel.modules.knowledge.integration;

import com.freetravel.config.KnowledgeProperties;
import com.freetravel.modules.knowledge.dto.KnowledgeDtos.WebSearchResult;
import com.freetravel.modules.knowledge.port.WebSearchPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CRAG Web 纠正：DuckDuckGo HTML Lite 检索（无需 API Key）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DuckDuckGoWebSearchAdapter implements WebSearchPort {

    private static final Pattern RESULT = Pattern.compile(
            "class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>([^<]+)</a>.*?class=\"result__snippet\"[^>]*>([^<]*)",
            Pattern.DOTALL);

    private final KnowledgeProperties properties;

    @Override
    public List<WebSearchResult> search(String query, int limit) {
        if (!properties.getWebSearch().isEnabled()) {
            return List.of();
        }
        int cap = Math.min(limit, properties.getWebSearch().getMaxResults());
        try {
            String q = URLEncoder.encode(query, StandardCharsets.UTF_8);
            RestClient client = RestClient.builder()
                    .baseUrl("https://lite.duckduckgo.com")
                    .defaultHeader("User-Agent", "FreeTravel-CRAG/1.0")
                    .build();
            String html = client.get()
                    .uri("/lite/?q=" + q)
                    .retrieve()
                    .body(String.class);
            if (html == null) {
                return List.of();
            }
            List<WebSearchResult> out = new ArrayList<>();
            Matcher m = RESULT.matcher(html);
            while (m.find() && out.size() < cap) {
                out.add(WebSearchResult.builder()
                        .url(clean(m.group(1)))
                        .title(clean(m.group(2)))
                        .snippet(clean(m.group(3)))
                        .build());
            }
            return out;
        } catch (Exception e) {
            log.warn("Web search failed: {}", e.getMessage());
            return List.of();
        }
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace("&amp;", "&").replaceAll("\\s+", " ").trim();
    }
}
