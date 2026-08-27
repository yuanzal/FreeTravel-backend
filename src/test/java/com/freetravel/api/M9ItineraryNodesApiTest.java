package com.freetravel.api;

import com.freetravel.modules.geo.domain.DestinationEntity;
import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.repository.DestinationRepository;
import com.freetravel.modules.itinerary.repository.TravelRouteRepository;
import com.freetravel.modules.resource.domain.PoiEntity;
import com.freetravel.modules.resource.domain.VisaPolicyEntity;
import com.freetravel.modules.resource.repository.PoiRepository;
import com.freetravel.modules.resource.repository.VisaPolicyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M9-F1~F3 · 手动编排节点：新增 / 删除 / 排序（docs/单体架构设计/09-阶段2规划.md §4.3.1） */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M9ItineraryNodesApiTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DestinationRepository destinationRepository;
    @Autowired
    private PoiRepository poiRepository;
    @Autowired
    private VisaPolicyRepository visaPolicyRepository;
    @Autowired
    private TravelRouteRepository travelRouteRepository;

    @BeforeEach
    void seed() {
        travelRouteRepository.deleteAll();
        visaPolicyRepository.deleteAll();
        poiRepository.deleteAll();
        destinationRepository.deleteAll();

        destination("FRA", "法国", "France", "EUROPE", null, DestinationLevel.COUNTRY, true, 1);
        destination("PAR", "巴黎", "Paris", "EUROPE", "FRA", DestinationLevel.CITY, false, null);
        poi("poi_louvre", "PAR", "卢浮宫", "Louvre Museum");
        poi("poi_eiffel", "PAR", "埃菲尔铁塔", "Eiffel Tower");
        poi("poi_orsay", "PAR", "奥赛博物馆", "Musée d'Orsay");
        poi("poi_notredame", "PAR", "巴黎圣母院", "Notre-Dame");
        visa("CHN", "FRA", "SCHENGEN_VISA");
    }

    @Test
    void addDeleteAndReorderNodesWithOptimisticLock() throws Exception {
        String routeId = createRouteViaPlan();

        mockMvc.perform(post("/api/v1/itinerary/{id}/nodes", routeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": 1,
                                  "dayIndex": 1,
                                  "poiId": "poi_notredame",
                                  "startTime": "18:00",
                                  "endTime": "19:30"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.days[0].nodes[?(@.poiId=='poi_notredame')]").isNotEmpty());

        String detail = mockMvc.perform(get("/api/v1/itinerary/{id}", routeId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<String> day1Ids = com.jayway.jsonpath.JsonPath.read(detail, "$.data.days[0].nodes[*].nodeId");
        assertThat(day1Ids).hasSizeGreaterThanOrEqualTo(2);
        List<String> addedIds = com.jayway.jsonpath.JsonPath.read(
                detail, "$.data.days[0].nodes[?(@.poiId=='poi_notredame')].nodeId");
        assertThat(addedIds).isNotEmpty();
        String addedId = addedIds.get(addedIds.size() - 1);

        List<String> reversed = new java.util.ArrayList<>(day1Ids);
        java.util.Collections.reverse(reversed);
        String orderJson = """
                {
                  "version": 2,
                  "days": [
                    { "dayIndex": 1, "nodeIds": %s }
                  ]
                }
                """.formatted(toJsonArray(reversed));
        mockMvc.perform(put("/api/v1/itinerary/{id}/nodes/order", routeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.version").value(3))
                .andExpect(jsonPath("$.data.days[0].nodes[0].nodeId").value(reversed.get(0)));

        mockMvc.perform(delete("/api/v1/itinerary/{id}/nodes/{nodeId}", routeId, addedId)
                        .param("version", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.version").value(4));

        String afterDelete = mockMvc.perform(get("/api/v1/itinerary/{id}", routeId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<String> remaining = com.jayway.jsonpath.JsonPath.read(afterDelete, "$.data.days[0].nodes[*].nodeId");
        assertThat(remaining).doesNotContain(addedId);
    }

    @Test
    void nodeWritesReturn409OnVersionConflict() throws Exception {
        String routeId = createRouteViaPlan();

        mockMvc.perform(post("/api/v1/itinerary/{id}/nodes", routeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": 99,
                                  "dayIndex": 1,
                                  "poiId": "poi_orsay"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40900));

        mockMvc.perform(put("/api/v1/itinerary/{id}/nodes/order", routeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": 99,
                                  "days": [ { "dayIndex": 1, "nodeIds": [] } ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40900));

        mockMvc.perform(delete("/api/v1/itinerary/{id}/nodes/{nodeId}", routeId, "n_missing")
                        .param("version", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40900));
    }

    private String toJsonArray(List<String> ids) {
        return ids.stream()
                .map(id -> "\"" + id + "\"")
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private String createRouteViaPlan() throws Exception {
        String body = mockMvc.perform(post("/api/v1/agent/plan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destinations": ["PAR"],
                                  "days": 2,
                                  "budget": "MID",
                                  "passportCountry": "CHN"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String taskId = com.jayway.jsonpath.JsonPath.read(body, "$.data.taskId");
        waitUntilTerminal(taskId);
        String poll = mockMvc.perform(get("/api/v1/agent/plan/{taskId}", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(poll, "$.data.routeId");
    }

    private void waitUntilTerminal(String taskId) throws Exception {
        String status = "QUEUED";
        for (int i = 0; i < 50 && !isTerminal(status); i++) {
            TimeUnit.MILLISECONDS.sleep(100);
            String poll = mockMvc.perform(get("/api/v1/agent/plan/{taskId}", taskId))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            status = com.jayway.jsonpath.JsonPath.read(poll, "$.data.status");
        }
        assertThat(status).isIn("SUCCESS", "DEGRADED");
    }

    private boolean isTerminal(String status) {
        return "SUCCESS".equals(status) || "DEGRADED".equals(status) || "FAILED".equals(status);
    }

    private void destination(String id, String cn, String en, String continent, String parent,
                             DestinationLevel level, boolean hot, Integer rank) {
        DestinationEntity e = new DestinationEntity();
        e.setId(id);
        e.setNameCn(cn);
        e.setNameEn(en);
        e.setContinent(continent);
        e.setParentId(parent);
        e.setLevel(level);
        e.setTagsJson("[\"demo\"]");
        e.setHot(hot);
        e.setHotRank(rank);
        e.setSearchText(cn + " " + en + " " + id);
        destinationRepository.save(e);
    }

    private void poi(String id, String cityId, String cn, String en) {
        PoiEntity e = new PoiEntity();
        e.setId(id);
        e.setCityId(cityId);
        e.setNameCn(cn);
        e.setNameEn(en);
        e.setTagsJson("[\"艺术\"]");
        e.setLat(BigDecimal.valueOf(48.8));
        e.setLng(BigDecimal.valueOf(2.3));
        e.setBrief(cn);
        poiRepository.save(e);
    }

    private void visa(String passport, String destination, String policyType) {
        VisaPolicyEntity e = new VisaPolicyEntity();
        e.setPassportCountry(passport);
        e.setDestinationId(destination);
        e.setPolicyType(policyType);
        e.setDifficultyLevel(3);
        e.setProcessingDays(15);
        e.setBriefRequirement("test");
        visaPolicyRepository.save(e);
    }
}
