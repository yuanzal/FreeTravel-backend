package com.freetravel.modules.geo.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "destination")
public class DestinationEntity {

    @Id
    @Column(length = 16)
    private String id;

    @Column(nullable = false, length = 128)
    private String nameCn;

    @Column(nullable = false, length = 128)
    private String nameEn;

    /** CSC native（当地官方写法）；一级行政区列表始终展示 */
    @Column(length = 128)
    private String nameNative;

    @Column(nullable = false, length = 32)
    private String continent;

    @Column(length = 16)
    private String parentId;

    @Column(length = 512)
    private String coverImageUrl;

    /** JSON 数组字符串（库表为 JSON） */
    @Column(length = 1024)
    private String tagsJson;

    @Column(nullable = false)
    private Boolean hot = false;

    private Integer hotRank;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DestinationLevel level = DestinationLevel.COUNTRY;

    @Column(length = 8)
    private String isoCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PopulationTier populationTier = PopulationTier.NORMAL;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String introMd;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String travelTipsMd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DataSource dataSource = DataSource.SEED;

    @Column(length = 512)
    private String searchText;

    @Column(length = 16)
    private String externalSource;

    @Column(length = 32)
    private String externalId;

    private BigDecimal latitude;

    private BigDecimal longitude;

    @Column(length = 64)
    private String timezone;

    @Column(nullable = false)
    private Boolean featured = false;
}
