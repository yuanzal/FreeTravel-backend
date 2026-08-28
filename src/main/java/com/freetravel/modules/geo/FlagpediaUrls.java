package com.freetravel.modules.geo;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;

/**
 * Flagpedia（flagpedia.asia / flagpedia.net）官方 CDN：{@code https://flagcdn.com}。
 * 按 ISO 3166-1 alpha-2 引用国旗图，可免费嵌入。
 */
public final class FlagpediaUrls {

    public static final String CDN = "https://flagcdn.com";
    public static final int DEFAULT_WIDTH = 640;

    private static final Map<String, String> ISO3_TO_ISO2;

    static {
        Map<String, String> map = new HashMap<>();
        for (String iso2 : Locale.getISOCountries()) {
            try {
                String iso3 = new Locale("", iso2).getISO3Country();
                if (iso3 != null && !iso3.isBlank()) {
                    map.put(iso3.toUpperCase(Locale.ROOT), iso2.toLowerCase(Locale.ROOT));
                }
            } catch (MissingResourceException ignored) {
                // 个别代码无 ISO3
            }
        }
        map.put("XKX", "xk");
        ISO3_TO_ISO2 = Collections.unmodifiableMap(map);
    }

    private FlagpediaUrls() {}

    /** @return 如 {@code https://flagcdn.com/w640/jp.png}；无法解析则 null */
    public static String pngUrl(String iso2Or3) {
        String iso2 = toIso2(iso2Or3);
        if (iso2 == null) {
            return null;
        }
        return CDN + "/w" + DEFAULT_WIDTH + "/" + iso2 + ".png";
    }

    public static String toIso2(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String c = code.trim().toLowerCase(Locale.ROOT);
        if (c.length() == 2 && c.chars().allMatch(Character::isLetter)) {
            return c;
        }
        if (c.length() == 3) {
            return ISO3_TO_ISO2.get(c.toUpperCase(Locale.ROOT));
        }
        return null;
    }
}
