package com.freetravel.modules.flight.integration;

import com.freetravel.modules.flight.dto.FlightDealDTO;
import com.freetravel.modules.flight.dto.FlightDtos;
import com.freetravel.modules.flight.port.FlightDealPort;
import com.freetravel.modules.flight.port.FlightSearchPort;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 开发期确定性特价数据。覆盖「任意出发 → 指定目的地」演示，不调外部网络。
 */
public class StubFlightAdapter implements FlightSearchPort, FlightDealPort {

    private static final String SOURCE = "STUB";
    private static final String CNY = "CNY";

    private record Seed(
            String origin,
            String originName,
            String destination,
            String destinationName,
            int price,
            String airline,
            String airlineName,
            int dayOfMonth) {
    }

    private static final List<Seed> SEEDS = List.of(
            seed("SHA", "上海", "TYO", "东京", 1280, "MU", "东方航空", 8),
            seed("PEK", "北京", "TYO", "东京", 1450, "CA", "国航", 12),
            seed("CAN", "广州", "TYO", "东京", 1180, "CZ", "南航", 15),
            seed("CTU", "成都", "TYO", "东京", 1620, "3U", "川航", 20),
            seed("HGH", "杭州", "TYO", "东京", 1350, "MU", "东方航空", 5),
            seed("SHA", "上海", "PAR", "巴黎", 3980, "AF", "法航", 10),
            seed("PEK", "北京", "PAR", "巴黎", 4200, "CA", "国航", 18),
            seed("CAN", "广州", "PAR", "巴黎", 4550, "CZ", "南航", 22),
            seed("SHA", "上海", "BKK", "曼谷", 890, "FM", "上航", 6),
            seed("PEK", "北京", "BKK", "曼谷", 980, "CA", "国航", 9),
            seed("CAN", "广州", "BKK", "曼谷", 720, "CZ", "南航", 14),
            seed("CTU", "成都", "BKK", "曼谷", 1100, "3U", "川航", 21),
            seed("SHA", "上海", "ZRH", "苏黎世", 4680, "LX", "瑞士航空", 11),
            seed("PEK", "北京", "ZRH", "苏黎世", 5100, "CA", "国航", 16),
            seed("SHA", "上海", "SIN", "新加坡", 1050, "SQ", "新加坡航空", 7),
            seed("CAN", "广州", "SIN", "新加坡", 880, "CZ", "南航", 13),
            seed("PEK", "北京", "SEL", "首尔", 780, "KE", "大韩航空", 4),
            seed("SHA", "上海", "SEL", "首尔", 650, "MU", "东方航空", 19)
    );

    private static Seed seed(
            String origin, String originName, String dest, String destName,
            int price, String airline, String airlineName, int day) {
        return new Seed(origin, originName, dest, destName, price, airline, airlineName, day);
    }

    @Override
    public List<FlightDealDTO> hotDeals(int limit) {
        int cap = Math.max(1, Math.min(limit, 50));
        return materialize(defaultMonth()).stream()
                .sorted(Comparator.comparingInt(FlightDealDTO::getPrice))
                .limit(cap)
                .toList();
    }

    @Override
    public List<FlightDealDTO> dealsTo(String destination, String month) {
        String dest = normalizeCode(destination);
        YearMonth ym = parseMonth(month);
        return materialize(ym).stream()
                .filter(d -> dest.equals(d.getDestination()))
                .sorted(Comparator.comparingInt(FlightDealDTO::getPrice))
                .toList();
    }

    @Override
    public List<FlightDealDTO> search(FlightDtos.SearchQuery query) {
        String origin = normalizeCode(query.getOrigin());
        String dest = normalizeCode(query.getDestination());
        LocalDate target = parseDate(query.getDate());
        int flex = Math.max(0, Math.min(query.getFlexDays(), 14));
        YearMonth ym = target != null ? YearMonth.from(target) : defaultMonth();
        return materialize(ym).stream()
                .filter(d -> origin.equals(d.getOrigin()) && dest.equals(d.getDestination()))
                .filter(d -> withinFlex(d.getDepartDate(), target, flex))
                .sorted(Comparator.comparingInt(FlightDealDTO::getPrice))
                .toList();
    }

    @Override
    public List<FlightDealDTO> reverseSearch(FlightDtos.ReverseQuery query) {
        String dest = normalizeCode(query.getDestination());
        LocalDate from = parseDate(query.getDateFrom());
        LocalDate to = parseDate(query.getDateTo());
        YearMonth ym = from != null ? YearMonth.from(from) : defaultMonth();
        List<FlightDealDTO> list = new ArrayList<>(materialize(ym));
        if (to != null && !YearMonth.from(to).equals(ym)) {
            list.addAll(materialize(YearMonth.from(to)));
        }
        return list.stream()
                .filter(d -> dest.equals(d.getDestination()))
                .filter(d -> inRange(d.getDepartDate(), from, to))
                .filter(d -> query.getMaxPrice() == null || d.getPrice() <= query.getMaxPrice())
                .filter(d -> currencyMatches(query.getCurrency(), d.getCurrency()))
                .sorted(sortComparator(query.getSort()))
                .collect(Collectors.toList());
    }

    private List<FlightDealDTO> materialize(YearMonth month) {
        List<FlightDealDTO> list = new ArrayList<>(SEEDS.size());
        for (Seed seed : SEEDS) {
            int day = Math.min(seed.dayOfMonth(), month.lengthOfMonth());
            FlightDealDTO dto = new FlightDealDTO();
            dto.setOrigin(seed.origin());
            dto.setOriginName(seed.originName());
            dto.setDestination(seed.destination());
            dto.setDestinationName(seed.destinationName());
            dto.setPrice(seed.price());
            dto.setCurrency(CNY);
            dto.setDepartDate(month.atDay(day).toString());
            dto.setAirline(seed.airline());
            dto.setAirlineName(seed.airlineName());
            dto.setCabin("ECONOMY");
            dto.setSource(SOURCE);
            list.add(dto);
        }
        return list;
    }

    private static YearMonth defaultMonth() {
        return YearMonth.now().plusMonths(1);
    }

    private static YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return defaultMonth();
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("month 格式应为 yyyy-MM");
        }
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean withinFlex(String depart, LocalDate target, int flexDays) {
        if (target == null) {
            return true;
        }
        LocalDate date = LocalDate.parse(depart);
        long diff = Math.abs(date.toEpochDay() - target.toEpochDay());
        return diff <= flexDays;
    }

    private static boolean inRange(String depart, LocalDate from, LocalDate to) {
        LocalDate date = LocalDate.parse(depart);
        if (from != null && date.isBefore(from)) {
            return false;
        }
        if (to != null && date.isAfter(to)) {
            return false;
        }
        return true;
    }

    private static boolean currencyMatches(String requested, String actual) {
        if (requested == null || requested.isBlank()) {
            return true;
        }
        return requested.trim().equalsIgnoreCase(actual);
    }

    private static Comparator<FlightDealDTO> sortComparator(String sort) {
        if (sort != null && sort.equalsIgnoreCase("date_asc")) {
            return Comparator.comparing(FlightDealDTO::getDepartDate)
                    .thenComparingInt(FlightDealDTO::getPrice);
        }
        return Comparator.comparingInt(FlightDealDTO::getPrice)
                .thenComparing(FlightDealDTO::getDepartDate);
    }
}
