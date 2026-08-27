package com.freetravel.api;

import com.freetravel.modules.geo.domain.DestinationEntity;
import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.repository.DestinationRepository;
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
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M3AgentApiTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DestinationRepository destinationRepository;
    @Autowired
    private PoiRepository poiRepository;
    @Autowired
    private VisaPolicyRepository visaPolicyRepository;

    @BeforeEach
    void seed() {
        visaPolicyRepository.deleteAll();
        poiRepository.deleteAll();
        destinationRepository.deleteAll();

        destination("EUR", "欧洲", "Europe", "EUROPE", null, DestinationLevel.CONTINENT, false, null);
        destination("FRA", "法国", "France", "EUROPE", "EUR", DestinationLevel.COUNTRY, true, 1);
        destination("CHE", "瑞士", "Switzerland", "EUROPE", "EUR", DestinationLevel.COUNTRY, true, 2);
        destination("PAR", "巴黎", "Paris", "EUROPE", "FRA", DestinationLevel.CITY, false, null);
        destination("ZRH", "苏黎世", "Zurich", "EUROPE", "CHE", DestinationLevel.CITY, false, null);

        poi("poi_louvre", "PAR", "卢浮宫", "Louvre Museum");
        poi("poi_eiffel", "PAR", "埃菲尔铁塔", "Eiffel Tower");
        poi("poi_orsay", "PAR", "奥赛博物馆", "Musée d'Orsay");
        poi("poi_notredame", "PAR", "巴黎圣母院", "Notre-Dame");
        poi("poi_seefeld", "ZRH", "苏黎世湖", "Lake Zurich");
        poi("poi_oldtown", "ZRH", "苏黎世老城", "Zurich Old Town");
        poi("poi_kunsthaus", "ZRH", "苏黎世美术馆", "Kunsthaus Zurich");

        visa("CHN", "FRA", "SCHENGEN_VISA");
        visa("CHN", "CHE", "SCHENGEN_VISA");
    }

    @Test
    @Transactional
    void planReturnsTaskIdImmediately() throws Exception {
        mockMvc.perform(post("/api/v1/agent/plan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destinations": ["PAR"],
                                  "days": 3,
                                  "budget": "MID",
                                  "passportCountry": "CHN",
                                  "userPrompt": "喜欢艺术"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.taskId").value(startsWith("tsk_")))
                .andExpect(jsonPath("$.data.status").value("QUEUED"));
    }

    @Test
    void planPipelineCompletesWithRoute() throws Exception {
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

        mockMvc.perform(get("/api/v1/agent/plan/{taskId}", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.routeId").value(startsWith("rt_")));

        mockMvc.perform(get("/api/v1/agent/trace/{taskId}", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.events").isArray())
                .andExpect(jsonPath("$.data.events[?(@.eventType == 'step')]").exists())
                .andExpect(jsonPath("$.data.events[?(@.eventType == 'detail')]").exists())
                .andExpect(jsonPath("$.data.status").exists())
                .andExpect(jsonPath("$.data.eventCount").isNumber());
    }

    @Test
    void planPipelineSupportsMultipleDestinations() throws Exception {
        String body = mockMvc.perform(post("/api/v1/agent/plan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destinations": ["PAR", "ZRH"],
                                  "days": 4,
                                  "budget": "MID",
                                  "passportCountry": "CHN"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String taskId = com.jayway.jsonpath.JsonPath.read(body, "$.data.taskId");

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

        String poll = mockMvc.perform(get("/api/v1/agent/plan/{taskId}", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String routeId = com.jayway.jsonpath.JsonPath.read(poll, "$.data.routeId");
        assertThat(routeId).startsWith("rt_");

        mockMvc.perform(get("/api/v1/itinerary/{routeId}", routeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.days[*].cityId", hasItems("PAR", "ZRH")));
    }

    @Test
    @Transactional
    void planRejectsCountryDestination() throws Exception {
        mockMvc.perform(post("/api/v1/agent/plan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destinations": ["FRA"],
                                  "days": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @Transactional
    void planRejectsEmptyDestinations() throws Exception {
        mockMvc.perform(post("/api/v1/agent/plan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destinations": [],
                                  "days": 3
                                }
                                """))
                .andExpect(status().isBadRequest());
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
