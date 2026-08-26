package com.freetravel.modules.geo.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class DestinationDTO {
    private String destinationId;
    private String nameCn;
    private String nameEn;
    private String continent;
    private String parentId;
    private String coverImageUrl;
    private List<String> tags;
    /** 按查看者护照国注入，非国家固有属性 */
    private Map<String, Object> visaSummaryForViewer;
}
