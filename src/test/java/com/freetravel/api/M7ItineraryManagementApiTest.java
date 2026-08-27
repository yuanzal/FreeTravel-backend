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

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M7 · 我的行程管理：删除 / 改名 / 复制（详见 docs/单体架构设计/09-阶段2规划.md §4.4） */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class M7ItineraryManagementApiTest {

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
        visa("CHN", "FRA", "SCHENGEN_VISA");
    }

    @Test
    void deleteRenameAndDuplicateRequireOwner() throws Exception {
        String ownerToken = registerAndLogin("m7_owner");
        String otherToken = registerAndLogin("m7_other");

        String routeId = createRouteViaPlan();
        saveOwnedRoute(ownerToken, routeId, "我的法国之旅");

        // 未登录不可操作
        mockMvc.perform(patch("/api/v1/itinerary/{id}", routeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"改名\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/itinerary/{id}", routeId))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/itinerary/{id}/duplicate", routeId))
                .andExpect(status().isForbidden());

        // 非 owner 登录态操作 -> 40300
        mockMvc.perform(patch("/api/v1/itinerary/{id}", routeId)
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"改名\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40300));

        // owner 改名
        mockMvc.perform(patch("/api/v1/itinerary/{id}", routeId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"法瑞十日游\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("法瑞十日游"));

        mockMvc.perform(get("/api/v1/itinerary/me")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("法瑞十日游"))
                .andExpect(jsonPath("$.data[0].dayCount").value(2));

        // owner 复制
        String duplicateBody = mockMvc.perform(post("/api/v1/itinerary/{id}/duplicate", routeId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("法瑞十日游 副本"))
                .andExpect(jsonPath("$.data.version").value(1))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String duplicatedRouteId = com.jayway.jsonpath.JsonPath.read(duplicateBody, "$.data.routeId");
        org.assertj.core.api.Assertions.assertThat(duplicatedRouteId).isNotEqualTo(routeId);

        mockMvc.perform(get("/api/v1/itinerary/me")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // owner 删除原行程
        mockMvc.perform(delete("/api/v1/itinerary/{id}", routeId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/itinerary/{id}", routeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40400));

        mockMvc.perform(get("/api/v1/itinerary/me")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].routeId").value(duplicatedRouteId));
    }

    private String registerAndLogin(String username) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "secret12"
                                }
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.data.token");
    }

    private void saveOwnedRoute(String token, String routeId, String title) throws Exception {
        mockMvc.perform(post("/api/v1/itinerary")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "routeId": "%s",
                                  "title": "%s",
                                  "route": {
                                    "routeId": "%s",
                                    "title": "%s",
                                    "version": 1,
                                    "days": []
                                  }
                                }
                                """.formatted(routeId, title, routeId, title)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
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
