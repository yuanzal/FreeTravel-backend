package com.freetravel.modules.flight.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.config.FlightProperties;
import com.freetravel.modules.flight.dto.FlightDealDTO;
import com.freetravel.modules.flight.dto.FlightDtos;
import com.freetravel.modules.flight.port.FlightDealPort;
import com.freetravel.modules.flight.port.FlightSearchPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 转发外部机票项目 HTTP。约定对方提供与本模块相近的路径，响应为
 * {@code { code, data: FlightDealDTO[] }} 或裸数组。字段名不一致时改本类即可。
 */
@Slf4j
public class ExternalFlightAdapter implements FlightSearchPort, FlightDealPort {

    private final FlightProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient client;

    public ExternalFlightAdapter(FlightProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeoutMs());
        factory.setReadTimeout(properties.getTimeoutMs());
        String base = properties.getBaseUrl() == null ? "" : properties.getBaseUrl().trim();
        this.client = RestClient.builder()
                .baseUrl(base)
                .requestFactory(factory)
                .build();
    }

    @Override
    public List<FlightDealDTO> hotDeals(int limit) {
        return get("/deals/hot", uri -> uri.queryParam("limit", limit));
    }

    @Override
    public List<FlightDealDTO> dealsTo(String destination, String month) {
        return get("/deals/to", uri -> {
            uri.queryParam("destination", destination);
            if (month != null && !month.isBlank()) {
                uri.queryParam("month", month);
            }
            return uri;
        });
    }

    @Override
    public List<FlightDealDTO> search(FlightDtos.SearchQuery query) {
        return get("/search", uri -> {
            uri.queryParam("origin", query.getOrigin());
            uri.queryParam("destination", query.getDestination());
            if (query.getDate() != null && !query.getDate().isBlank()) {
                uri.queryParam("date", query.getDate());
            }
            uri.queryParam("flexDays", query.getFlexDays());
            return uri;
        });
    }

    @Override
    public List<FlightDealDTO> reverseSearch(FlightDtos.ReverseQuery query) {
        return get("/search/reverse", uri -> {
            uri.queryParam("destination", query.getDestination());
            if (query.getDateFrom() != null) {
                uri.queryParam("from", query.getDateFrom());
            }
            if (query.getDateTo() != null) {
                uri.queryParam("to", query.getDateTo());
            }
            if (query.getMaxPrice() != null) {
                uri.queryParam("maxPrice", query.getMaxPrice());
            }
            if (query.getCurrency() != null) {
                uri.queryParam("currency", query.getCurrency());
            }
            if (query.getSort() != null) {
                uri.queryParam("sort", query.getSort());
            }
            return uri;
        });
    }

    private List<FlightDealDTO> get(String path, Function<UriBuilder, UriBuilder> params) {
        requireBaseUrl();
        try {
            String body = client.get()
                    .uri(uri -> params.apply(uri.path(path)).build())
                    .retrieve()
                    .body(String.class);
            return parseDeals(body);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("External flight API failed path={}", path, ex);
            throw new BusinessException(ErrorCode.INTERNAL, "机票服务暂不可用");
        }
    }

    private void requireBaseUrl() {
        if (properties.getBaseUrl() == null || properties.getBaseUrl().isBlank()) {
            throw new BusinessException(ErrorCode.INTERNAL, "未配置外部机票接口（freetravel.flight.base-url）");
        }
    }

    private List<FlightDealDTO> parseDeals(String body) throws Exception {
        if (body == null || body.isBlank()) {
            return List.of();
        }
        JsonNode root = objectMapper.readTree(body);
        JsonNode array = root;
        if (root.isObject()) {
            if (root.has("code") && root.path("code").asInt(0) != 0) {
                String msg = root.path("message").asText("机票服务返回错误");
                throw new BusinessException(ErrorCode.INTERNAL, msg);
            }
            array = root.has("data") ? root.get("data") : root;
        }
        if (array == null || !array.isArray()) {
            return List.of();
        }
        List<FlightDealDTO> list = new ArrayList<>();
        for (JsonNode node : array) {
            FlightDealDTO dto = objectMapper.treeToValue(node, FlightDealDTO.class);
            if (dto.getSource() == null || dto.getSource().isBlank()) {
                dto.setSource("EXTERNAL");
            }
            if (dto.getCurrency() == null || dto.getCurrency().isBlank()) {
                dto.setCurrency("CNY");
            }
            list.add(dto);
        }
        return list;
    }
}
