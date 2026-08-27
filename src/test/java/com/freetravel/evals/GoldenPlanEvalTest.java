package com.freetravel.evals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.modules.agent.dto.AgentDtos;
import com.freetravel.modules.agent.pipeline.AgentPipeline;
import com.freetravel.modules.agent.pipeline.PipelineStepListener;
import com.freetravel.modules.agent.validation.RouteSchemaValidator;
import com.freetravel.modules.geo.domain.DestinationLevel;
import com.freetravel.modules.geo.domain.DestinationEntity;
import com.freetravel.modules.geo.repository.DestinationRepository;
import com.freetravel.modules.itinerary.dto.RouteDTO;
import com.freetravel.modules.resource.domain.PoiEntity;
import com.freetravel.modules.resource.domain.VisaPolicyEntity;
import com.freetravel.modules.resource.repository.PoiRepository;
import com.freetravel.modules.resource.repository.VisaPolicyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M3-F5：黄金集初跑，输出 SchemaPassRate 等指标（日志 + 断言）。
 */
@SpringBootTest
@ActiveProfiles("test")
class GoldenPlanEvalTest {

    private static final Logger log = LoggerFactory.getLogger(GoldenPlanEvalTest.class);

    @Autowired
    private AgentPipeline agentPipeline;
    @Autowired
    private RouteSchemaValidator routeSchemaValidator;
    @Autowired
    private ObjectMapper objectMapper;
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

        destination("FRA", "法国", "France", "EUROPE", "EUR", DestinationLevel.COUNTRY, true, 1);
        destination("CHE", "瑞士", "Switzerland", "EUROPE", "EUR", DestinationLevel.COUNTRY, true, 2);
        destination("EUR", "欧洲", "Europe", "EUROPE", null, DestinationLevel.CONTINENT, false, null);
        destination("PAR", "巴黎", "Paris", "EUROPE", "FRA", DestinationLevel.CITY, false, null);
        destination("ZRH", "苏黎世", "Zurich", "EUROPE", "CHE", DestinationLevel.CITY, false, null);

        poi("poi_louvre", "PAR", "卢浮宫");
        poi("poi_eiffel", "PAR", "埃菲尔铁塔");
        poi("poi_orsay", "PAR", "奥赛博物馆");
        poi("poi_notredame", "PAR", "巴黎圣母院");
        poi("poi_montmartre", "PAR", "蒙马特");
        poi("poi_seefeld", "ZRH", "苏黎世湖");
        poi("poi_oldtown", "ZRH", "苏黎世老城");
        poi("poi_kunsthaus", "ZRH", "苏黎世美术馆");
        poi("poi_uethliberg", "ZRH", "于特里贝格");
        poi("poi_bahnhof", "ZRH", "班霍夫大街");

        visa("CHN", "FRA");
        visa("CHN", "CHE");
    }

    @Test
    void goldenPlansSchemaPassRate() throws Exception {
        List<GoldenCase> cases = loadGoldenCases();
        assertThat(cases).isNotEmpty();

        int pass = 0;
        int total = cases.size();
        List<String> failures = new ArrayList<>();

        for (GoldenCase c : cases) {
            try {
                AgentDtos.PlanRequest request = new AgentDtos.PlanRequest();
                request.setDestinations(c.destinations());
                request.setDays(c.days());
                request.setBudget(c.budget());
                request.setPassportCountry(c.passportCountry());
                request.setUserPrompt(c.userPrompt());

                String taskId = "eval_" + UUID.randomUUID().toString().substring(0, 8);
                RouteDTO route = agentPipeline.run(taskId, request, PipelineStepListener.NOOP);
                routeSchemaValidator.validate(route);

                if (c.expectSchemaPass()) {
                    pass++;
                }
            } catch (Exception ex) {
                failures.add(c.id() + ": " + ex.getMessage());
                if (!c.expectSchemaPass()) {
                    pass++;
                }
            }
        }

        double rate = total == 0 ? 0 : (pass * 100.0 / total);
        log.info("GoldenPlanEval SchemaPassRate={}/{} ({}%)", pass, total, String.format("%.1f", rate));
        failures.forEach(msg -> log.warn("GoldenPlanEval failure: {}", msg));

        assertThat(pass).isGreaterThanOrEqualTo((int) Math.ceil(total * 0.8));
    }

    private List<GoldenCase> loadGoldenCases() throws Exception {
        Path path = Path.of("evals", "golden_plans.jsonl");
        if (!Files.exists(path)) {
            path = Path.of("..", "evals", "golden_plans.jsonl");
        }
        if (!Files.exists(path)) {
            var resource = new ClassPathResource("evals/golden_plans.jsonl");
            if (resource.exists()) {
                return parseLines(new BufferedReader(
                        new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)));
            }
        }
        return parseLines(Files.newBufferedReader(path, StandardCharsets.UTF_8));
    }

    private List<GoldenCase> parseLines(BufferedReader reader) throws Exception {
        List<GoldenCase> list = new ArrayList<>();
        try (reader) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                JsonNode node = objectMapper.readTree(line);
                list.add(new GoldenCase(
                        node.path("id").asText(),
                        jsonArrayToList(node.get("destinations")),
                        node.path("days").asInt(3),
                        node.path("budget").asText("MID"),
                        node.path("passportCountry").asText("CHN"),
                        node.path("userPrompt").asText(null),
                        node.path("expectSchemaPass").asBoolean(true)));
            }
        }
        return list;
    }

    private List<String> jsonArrayToList(JsonNode array) {
        List<String> list = new ArrayList<>();
        if (array != null && array.isArray()) {
            array.forEach(n -> list.add(n.asText()));
        }
        return list;
    }

    private record GoldenCase(
            String id,
            List<String> destinations,
            int days,
            String budget,
            String passportCountry,
            String userPrompt,
            boolean expectSchemaPass) {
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

    private void poi(String id, String cityId, String cn) {
        PoiEntity e = new PoiEntity();
        e.setId(id);
        e.setCityId(cityId);
        e.setNameCn(cn);
        e.setNameEn(cn);
        e.setTagsJson("[\"艺术\"]");
        e.setLat(BigDecimal.valueOf(48.8));
        e.setLng(BigDecimal.valueOf(2.3));
        e.setBrief(cn);
        poiRepository.save(e);
    }

    private void visa(String passport, String destination) {
        VisaPolicyEntity e = new VisaPolicyEntity();
        e.setPassportCountry(passport);
        e.setDestinationId(destination);
        e.setPolicyType("SCHENGEN_VISA");
        e.setDifficultyLevel(3);
        e.setProcessingDays(15);
        e.setBriefRequirement("test");
        visaPolicyRepository.save(e);
    }
}
