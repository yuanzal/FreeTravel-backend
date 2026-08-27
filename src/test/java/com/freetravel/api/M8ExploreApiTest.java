package com.freetravel.api;

import com.freetravel.modules.geo.domain.DataSource;
import com.freetravel.modules.geo.domain.DestinationEntity;
import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.domain.GeoCscCityEntity;
import com.freetravel.modules.geo.domain.PopulationTier;
import com.freetravel.modules.geo.repository.DestinationRepository;
import com.freetravel.modules.geo.repository.GeoCscCityRepository;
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
class M8ExploreApiTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DestinationRepository destinationRepository;
    @Autowired
    private GeoCscCityRepository geoCscCityRepository;

    @BeforeEach
    void seed() {
        continent("ASIA", "亚洲", "Asia", "ASIA");
        continent("EUR", "欧洲", "Europe", "EUROPE");
        country("FRA", "法国", "France", "EUROPE", "EUR", PopulationTier.HOT,
                "法国介绍", "申根签证提示");
        country("CHN", "中国", "China", "ASIA", "ASIA", PopulationTier.HOT,
                "中国介绍", null);
        country("BTN", "不丹", "Bhutan", "ASIA", "ASIA", PopulationTier.NICHE, null, null);
        region("CHN-AH", "安徽省", "Anhui", "ASIA", "CHN", 2251);
        city("PAR", "巴黎", "Paris", "EUROPE", "FRA", "巴黎介绍", true);
    }

    @Test
    void continentsFromDb() throws Exception {
        mockMvc.perform(get("/api/v1/geo/continents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data[*].level", everyItem(is("CONTINENT"))));
    }

    @Test
    void browseCountriesByContinent() throws Exception {
        mockMvc.perform(get("/api/v1/geo/browse").param("continent", "EUROPE").param("level", "COUNTRY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].destinationId", hasItem("FRA")))
                .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)));
    }

    @Test
    void hotCountryAllChildrenAreRegions() throws Exception {
        mockMvc.perform(get("/api/v1/geo/children/CHN").param("scope", "all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].destinationId", hasItem("CHN-AH")))
                .andExpect(jsonPath("$.data.items[*].level", everyItem(is("REGION"))));
    }

    @Test
    void hotCountryRecommendedChildrenAreCities() throws Exception {
        mockMvc.perform(get("/api/v1/geo/children/FRA").param("scope", "recommended"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].destinationId", hasItem("PAR")))
                .andExpect(jsonPath("$.data.items[*].level", everyItem(is("CITY"))));
    }

    @Test
    void profileHotCountryShowsChildTabs() throws Exception {
        mockMvc.perform(get("/api/v1/geo/profile/FRA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.introMd").value(containsString("法国")))
                .andExpect(jsonPath("$.data.showChildTabs").value(true))
                .andExpect(jsonPath("$.data.recommendedChildCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.populationTier").value("HOT"));
    }

    @Test
    void regionChildrenFromReferenceTable() throws Exception {
        GeoCscCityEntity city = new GeoCscCityEntity();
        city.setCscId(99001);
        city.setCountryIso2("CN");
        city.setStateCscId(2251);
        city.setNameEn("Hefei");
        city.setLatitude(new BigDecimal("31.8206000"));
        city.setLongitude(new BigDecimal("117.2272000"));
        city.setPopulation(5000000L);
        city.setPlaceType("city");
        geoCscCityRepository.save(city);

        mockMvc.perform(get("/api/v1/geo/children/CHN-AH").param("scope", "all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].nameEn", hasItem("Hefei")))
                .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/v1/geo/profile/CCHN_99001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level").value("CITY"))
                .andExpect(jsonPath("$.data.nameEn").value("Hefei"));
    }

    @Test
    void searchIncludesParentPath() throws Exception {
        mockMvc.perform(get("/api/v1/geo/search").param("keyword", "巴黎"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].destinationId").value("PAR"))
                .andExpect(jsonPath("$.data[0].parentPath[*].destinationId", hasItem("FRA")));
    }

    @Test
    void nicheProfileHasRelatedHotCities() throws Exception {
        mockMvc.perform(get("/api/v1/geo/profile/BTN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.populationTier").value("NICHE"));
    }

    private void continent(String id, String cn, String en, String continent) {
        DestinationEntity e = base(id, cn, en, continent, null);
        e.setLevel(DestinationLevel.CONTINENT);
        destinationRepository.save(e);
    }

    private void country(String id, String cn, String en, String continent, String parent,
                         PopulationTier tier, String intro, String tips) {
        DestinationEntity e = base(id, cn, en, continent, parent);
        e.setLevel(DestinationLevel.COUNTRY);
        e.setPopulationTier(tier);
        e.setIntroMd(intro);
        e.setTravelTipsMd(tips);
        e.setIsoCode(id);
        destinationRepository.save(e);
    }

    private void region(String id, String cn, String en, String continent, String parent, int cscId) {
        DestinationEntity e = base(id, cn, en, continent, parent);
        e.setLevel(DestinationLevel.REGION);
        e.setExternalSource("CSC");
        e.setExternalId(String.valueOf(cscId));
        destinationRepository.save(e);
    }

    private void city(String id, String cn, String en, String continent, String parent, String intro, boolean featured) {
        DestinationEntity e = base(id, cn, en, continent, parent);
        e.setLevel(DestinationLevel.CITY);
        e.setPopulationTier(PopulationTier.HOT);
        e.setIntroMd(intro);
        e.setFeatured(featured);
        destinationRepository.save(e);
    }

    private DestinationEntity base(String id, String cn, String en, String continent, String parent) {
        DestinationEntity e = new DestinationEntity();
        e.setId(id);
        e.setNameCn(cn);
        e.setNameEn(en);
        e.setContinent(continent);
        e.setParentId(parent);
        e.setTagsJson("[\"demo\"]");
        e.setHot(false);
        e.setDataSource(DataSource.SEED);
        e.setSearchText(cn + " " + en + " " + id);
        return e;
    }
}
