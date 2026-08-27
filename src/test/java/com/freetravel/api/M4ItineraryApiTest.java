package com.freetravel.api;

import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.domain.DestinationEntity;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M4ItineraryApiTest {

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

        visa("CHN", "FRA", "SCHENGEN_VISA");
    }

    @Test
    void patchNodesIncrementsVersion() throws Exception {
        String routeId = createRouteViaPlan();

        mockMvc.perform(patch("/api/v1/itinerary/{id}/nodes", routeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": 1,
                                  "dayIndex": 1,
                                  "nodes": [
                                    {
                                      "nodeId": "n_custom",
                                      "poiId": "poi_louvre",
                                      "startTime": "08:00",
                                      "endTime": "10:00"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.days[0].nodes[0].nodeId").value("n_custom"));
    }

    @Test
    void patchNodesReturns409OnVersionConflict() throws Exception {
        String routeId = createRouteViaPlan();

        mockMvc.perform(patch("/api/v1/itinerary/{id}/nodes", routeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": 99,
                                  "dayIndex": 1,
                                  "nodes": []
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40900));
    }

    @Test
    void replanUpdatesSameRouteId() throws Exception {
        String routeId = createRouteViaPlan();

        String replanBody = mockMvc.perform(post("/api/v1/agent/replan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceRouteId": "%s",
                                  "version": 1,
                                  "replanDayIndex": 1,
                                  "lockedNodeIds": [],
                                  "userPrompt": "多安排博物馆"
                                }
                                """.formatted(routeId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.taskId").value(startsWith("tsk_")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String taskId = com.jayway.jsonpath.JsonPath.read(replanBody, "$.data.taskId");
        waitUntilTerminal(taskId);

        mockMvc.perform(get("/api/v1/agent/plan/{taskId}", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.routeId").value(routeId))
                .andExpect(jsonPath("$.data.status").value(org.hamcrest.Matchers.anyOf(
                        org.hamcrest.Matchers.is("SUCCESS"),
                        org.hamcrest.Matchers.is("DEGRADED"))));

        mockMvc.perform(get("/api/v1/itinerary/{routeId}", routeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));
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
        String routeId = com.jayway.jsonpath.JsonPath.read(poll, "$.data.routeId");
        assertThat(routeId).startsWith("rt_");
        return routeId;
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
        e.setTagsJson("[\"艺术\",\"博物馆\"]");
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
