package com.freetravel.modules.integration.mock;

import com.freetravel.modules.integration.port.WeatherPort;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class MockWeatherAdapter implements WeatherPort {

    @Override
    public Optional<WeatherBrief> brief(String cityId) {
        return Optional.of(new WeatherBrief(cityId, "晴，适合步行游览", 18.0));
    }
}
