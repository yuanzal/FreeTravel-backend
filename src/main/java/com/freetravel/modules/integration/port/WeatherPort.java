package com.freetravel.modules.integration.port;

import java.util.Optional;

public interface WeatherPort {

    record WeatherBrief(String cityId, String summary, Double tempC) {
    }

    Optional<WeatherBrief> brief(String cityId);
}
