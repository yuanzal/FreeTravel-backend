package com.freetravel.api;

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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class M2ExploreApiTest {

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
        destination("EUR", "欧洲", "Europe", "EUROPE", null, false, null);
        destination("FRA", "法国", "France", "EUROPE", "EUR", true, 1);
        destination("CHE", "瑞士", "Switzerland", "EUROPE", "EUR", true, 2);
        destination("ITA", "意大利", "Italy", "EUROPE", "EUR", true, 3);
        destination("JPN", "日本", "Japan", "ASIA", null, true, 4);
        destination("THA", "泰国", "Thailand", "ASIA", null, true, 5);
        destination("PAR", "巴黎", "Paris", "EUROPE", "FRA", false, null);
        destination("ZRH", "苏黎世", "Zurich", "EUROPE", "CHE", false, null);

        poi("poi_louvre", "PAR", "卢浮宫", "Louvre Museum");
        poi("poi_eiffel", "PAR", "埃菲尔铁塔", "Eiffel Tower");
        poi("poi_orsay", "PAR", "奥赛博物馆", "Musée d'Orsay");
        poi("poi_notredame", "PAR", "巴黎圣母院", "Notre-Dame");
        poi("poi_montmartre", "PAR", "蒙马特", "Montmartre");
        poi("poi_seefeld", "ZRH", "苏黎世湖", "Lake Zurich");
        poi("poi_oldtown", "ZRH", "苏黎世老城", "Zurich Old Town");
        poi("poi_kunsthaus", "ZRH", "苏黎世美术馆", "Kunsthaus Zurich");
        poi("poi_uethliberg", "ZRH", "于特里贝格", "Uetliberg");
        poi("poi_bahnhof", "ZRH", "班霍夫大街", "Bahnhofstrasse");

        visa("CHN", "FRA", "SCHENGEN_VISA");
        visa("CHN", "CHE", "SCHENGEN_VISA");
    }

    @Test
    void hotDestinationsContainFraAndChe() throws Exception {
        mockMvc.perform(get("/api/v1/geo/destinations/hot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.data[*].destinationId", hasItems("FRA", "CHE")));
    }

    @Test
    void searchSupportsChineseAndEnglish() throws Exception {
        mockMvc.perform(get("/api/v1/geo/search").param("keyword", "法国"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].destinationId", hasItem("FRA")));

        mockMvc.perform(get("/api/v1/geo/search").param("keyword", "France"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].destinationId", hasItem("FRA")));
    }

    @Test
    void destinationDetailById() throws Exception {
        mockMvc.perform(get("/api/v1/geo/destinations/FRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.destinationId").value("FRA"))
                .andExpect(jsonPath("$.data.nameCn").value("法国"))
                .andExpect(jsonPath("$.data.parentId").value("EUR"))
                .andExpect(jsonPath("$.data.coverImageUrl").value("https://flagcdn.com/w640/fr.png"));
    }

    @Test
    void poiSearchAndDetailForParisAndZurich() throws Exception {
        mockMvc.perform(get("/api/v1/resources/poi/search").param("cityId", "PAR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(5)));

        mockMvc.perform(get("/api/v1/resources/poi/search").param("cityId", "ZRH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(5)));

        mockMvc.perform(get("/api/v1/resources/poi/poi_louvre"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nameCn").value("卢浮宫"))
                .andExpect(jsonPath("$.data.cityId").value("PAR"));
    }

    @Test
    void visaChnFraAndChe() throws Exception {
        mockMvc.perform(get("/api/v1/resources/visa")
                        .param("passport", "CHN")
                        .param("destination", "FRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.policyType").value("SCHENGEN_VISA"));

        mockMvc.perform(get("/api/v1/resources/visa")
                        .param("passport", "CHN")
                        .param("destination", "CHE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.policyType").value("SCHENGEN_VISA"));
    }

    @Test
    void visaMissingParamsReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/resources/visa"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));

        mockMvc.perform(get("/api/v1/resources/visa")
                        .param("passport", "")
                        .param("destination", "FRA"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    private void destination(String id, String cn, String en, String continent, String parent,
                             boolean hot, Integer rank) {
        DestinationEntity e = new DestinationEntity();
        e.setId(id);
        e.setNameCn(cn);
        e.setNameEn(en);
        e.setContinent(continent);
        e.setParentId(parent);
        e.setTagsJson("[\"demo\"]");
        e.setHot(hot);
        e.setHotRank(rank);
        e.setSearchText(cn + " " + en + " " + id);
        if ("EUR".equals(id)) {
            e.setLevel(com.freetravel.modules.geo.domain.DestinationLevel.CONTINENT);
        } else if (parent != null && ("PAR".equals(id) || "ZRH".equals(id))) {
            e.setLevel(com.freetravel.modules.geo.domain.DestinationLevel.CITY);
        } else if (parent != null) {
            e.setLevel(com.freetravel.modules.geo.domain.DestinationLevel.COUNTRY);
        } else {
            e.setLevel(com.freetravel.modules.geo.domain.DestinationLevel.COUNTRY);
        }
        destinationRepository.save(e);
    }

    private void poi(String id, String cityId, String cn, String en) {
        PoiEntity e = new PoiEntity();
        e.setId(id);
        e.setCityId(cityId);
        e.setNameCn(cn);
        e.setNameEn(en);
        e.setTagsJson("[\"art\"]");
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
        e.setBriefRequirement("测试签证要求");
        visaPolicyRepository.save(e);
    }
}
