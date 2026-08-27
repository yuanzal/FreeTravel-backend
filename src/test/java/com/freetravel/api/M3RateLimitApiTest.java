package com.freetravel.api;

import com.freetravel.modules.agent.limit.AgentRateLimitService;
import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.domain.DestinationEntity;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "freetravel.rate-limit.plan-max-per-window=3")
class M3RateLimitApiTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AgentRateLimitService rateLimitService;
    @Autowired
    private DestinationRepository destinationRepository;
    @Autowired
    private PoiRepository poiRepository;
    @Autowired
    private VisaPolicyRepository visaPolicyRepository;

    @BeforeEach
    void seed() {
        rateLimitService.reset();
        visaPolicyRepository.deleteAll();
        poiRepository.deleteAll();
        destinationRepository.deleteAll();

        destination("FRA", "法国", "France", "EUROPE", null, DestinationLevel.COUNTRY, true, 1);
        destination("PAR", "巴黎", "Paris", "EUROPE", "FRA", DestinationLevel.CITY, false, null);
        poi("poi_louvre", "PAR", "卢浮宫", "Louvre Museum");
        visa("CHN", "FRA", "SCHENGEN_VISA");
    }

    @Test
    @Transactional
    void planReturns42900WhenExceedingLimit() throws Exception {
        String body = """
                {
                  "destinations": ["PAR"],
                  "days": 2,
                  "budget": "MID",
                  "passportCountry": "CHN"
                }
                """;

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/agent/plan")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }

        mockMvc.perform(post("/api/v1/agent/plan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(42900))
                .andExpect(jsonPath("$.message").value("请求过于频繁"));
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
        e.setLat(java.math.BigDecimal.valueOf(48.8));
        e.setLng(java.math.BigDecimal.valueOf(2.3));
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
