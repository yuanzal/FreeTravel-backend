package com.freetravel.modules.flight.service;

import com.freetravel.config.FlightProperties;
import com.freetravel.modules.flight.dto.FlightDealDTO;
import com.freetravel.modules.flight.dto.FlightDtos;
import com.freetravel.modules.flight.port.FlightDealPort;
import com.freetravel.modules.flight.port.FlightSearchPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class FlightQueryService {

    private final FlightSearchPort flightSearchPort;
    private final FlightDealPort flightDealPort;
    private final FlightProperties properties;

    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public List<FlightDealDTO> hotDeals(int limit) {
        int cap = limit <= 0 ? properties.getHotLimit() : Math.min(limit, 50);
        String key = "hot:" + cap;
        return cached(key, () -> flightDealPort.hotDeals(cap));
    }

    public List<FlightDealDTO> dealsTo(String destination, String month) {
        String dest = requireCode(destination, "destination");
        if (month != null && !month.isBlank()) {
            parseMonth(month);
        }
        String key = "to:" + dest + ":" + (month == null ? "" : month.trim());
        return cached(key, () -> flightDealPort.dealsTo(dest, month));
    }

    public List<FlightDealDTO> search(String origin, String destination, String date, int flexDays) {
        FlightDtos.SearchQuery query = new FlightDtos.SearchQuery();
        query.setOrigin(requireCode(origin, "origin"));
        query.setDestination(requireCode(destination, "destination"));
        query.setDate(date);
        query.setFlexDays(Math.max(0, flexDays));
        return flightSearchPort.search(query);
    }

    public List<FlightDealDTO> reverseSearch(
            String destination,
            String dateRange,
            String from,
            String to,
            Integer maxPrice,
            String currency,
            String sort) {
        String dest = requireCode(destination, "destination");
        String dateFrom = from;
        String dateTo = to;
        if ((!StringUtils.hasText(dateFrom) || !StringUtils.hasText(dateTo)) && StringUtils.hasText(dateRange)) {
            String[] parts = dateRange.split("[,/]");
            if (parts.length >= 2) {
                dateFrom = StringUtils.hasText(dateFrom) ? dateFrom : parts[0].trim();
                dateTo = StringUtils.hasText(dateTo) ? dateTo : parts[1].trim();
            }
        }
        if (maxPrice != null && maxPrice <= 0) {
            throw new IllegalArgumentException("maxPrice 须为正整数");
        }
        FlightDtos.ReverseQuery query = new FlightDtos.ReverseQuery();
        query.setDestination(dest);
        query.setDateFrom(blankToNull(dateFrom));
        query.setDateTo(blankToNull(dateTo));
        query.setMaxPrice(maxPrice);
        query.setCurrency(StringUtils.hasText(currency) ? currency.trim().toUpperCase(Locale.ROOT) : "CNY");
        query.setSort(StringUtils.hasText(sort) ? sort.trim() : "price_asc");
        return flightSearchPort.reverseSearch(query);
    }

    private List<FlightDealDTO> cached(String key, java.util.function.Supplier<List<FlightDealDTO>> loader) {
        int ttl = properties.getDealsCacheTtlSeconds();
        if (ttl <= 0) {
            return loader.get();
        }
        long now = System.currentTimeMillis();
        CacheEntry hit = cache.get(key);
        if (hit != null && hit.expireAt > now) {
            return hit.deals;
        }
        List<FlightDealDTO> deals = List.copyOf(loader.get());
        cache.put(key, new CacheEntry(deals, now + ttl * 1000L));
        return deals;
    }

    private static String requireCode(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(field + " 必填");
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static void parseMonth(String month) {
        try {
            YearMonth.parse(month.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("month 格式应为 yyyy-MM");
        }
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private record CacheEntry(List<FlightDealDTO> deals, long expireAt) {
    }
}
