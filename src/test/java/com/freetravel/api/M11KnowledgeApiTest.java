package com.freetravel.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M11KnowledgeApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void askReturnsAnswerWithCitationsForSeededDestination() throws Exception {
        mockMvc.perform(post("/api/v1/knowledge/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"destinationId":"TYO","question":"东京两天怎么玩？"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.answer").isNotEmpty())
                .andExpect(jsonPath("$.data.citations").isArray())
                .andExpect(jsonPath("$.data.citations.length()").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.retrievalSource").value("STUB"));
    }

    @Test
    void askRequiresDestinationAndQuestion() throws Exception {
        mockMvc.perform(post("/api/v1/knowledge/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void guidesListForUnknownDestinationIsEmpty() throws Exception {
        mockMvc.perform(get("/api/v1/knowledge/guides").param("destination", "ZZZ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void ingestThenListGuides() throws Exception {
        mockMvc.perform(post("/api/v1/knowledge/ingest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destinationId": "PAR",
                                  "documentId": "test-par-1",
                                  "title": "巴黎测试攻略",
                                  "url": "https://example.com/paris",
                                  "markdown": "卢浮宫需要预约。\\n塞纳河步行适合傍晚。"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/knowledge/guides").param("destination", "PAR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data[0].documentId").value("test-par-1"));
    }
}
