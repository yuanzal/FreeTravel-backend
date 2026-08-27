package com.freetravel.modules.geo.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class DestinationDTO {
    private String destinationId;
    private String nameCn;
    private String nameEn;
    /** CSC native；一级行政区与系统语言名双显时始终带上 */
    private String nameNative;
    private String continent;
    private String parentId;
    private String coverImageUrl;
    private List<String> tags;
    /** CONTINENT / COUNTRY / REGION / CITY */
    private String level;
    private String isoCode;
    /** HOT / NORMAL / NICHE */
    private String populationTier;
    /** 面包屑路径，如 亚洲 > 日本 > 东京 */
    private List<ParentPathItem> parentPath;
    /** 按查看者护照国注入，非国家固有属性 */
    private Map<String, Object> visaSummaryForViewer;

    @Data
    public static class ParentPathItem {
        private String destinationId;
        private String nameCn;
        private String level;
    }
}
