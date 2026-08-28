package com.freetravel.modules.geo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FlagpediaUrlsTest {

    @Test
    void mapsIso3AndIso2ToFlagcdn() {
        assertEquals("https://flagcdn.com/w640/jp.png", FlagpediaUrls.pngUrl("JPN"));
        assertEquals("https://flagcdn.com/w640/cn.png", FlagpediaUrls.pngUrl("CHN"));
        assertEquals("https://flagcdn.com/w640/fr.png", FlagpediaUrls.pngUrl("fr"));
        assertEquals("https://flagcdn.com/w640/hk.png", FlagpediaUrls.pngUrl("HKG"));
        assertEquals("https://flagcdn.com/w640/xk.png", FlagpediaUrls.pngUrl("XKX"));
        assertNull(FlagpediaUrls.pngUrl("ASIA"));
        assertNull(FlagpediaUrls.pngUrl(null));
    }
}
