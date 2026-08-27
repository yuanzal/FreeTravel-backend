package com.freetravel.modules.geo.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class DestinationProfileDTO extends DestinationDTO {
    private String introMd;
    private String travelTipsMd;
    private int childCount;
    /** 热门国家详情：是否展示「推荐 / 全部」双栏 */
    private boolean showChildTabs;
    private int recommendedChildCount;
    /** NICHE 国家展示的相关热门城市 */
    private List<DestinationDTO> relatedHotCities;
}
