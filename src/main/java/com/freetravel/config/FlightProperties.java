package com.freetravel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "freetravel.flight")
public class FlightProperties {

    /** true = Stub；false = 转发 ExternalFlightAdapter */
    private boolean mock = true;
    /** 外部机票项目根 URL，无尾斜杠。mock=false 时必填 */
    private String baseUrl = "";
    private int timeoutMs = 8000;
    /** 特价榜内存缓存 TTL；0 表示不缓存 */
    private int dealsCacheTtlSeconds = 60;
    private int hotLimit = 12;
}
