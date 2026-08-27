package com.freetravel.modules.geo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** DR5HN 城市参考表（只读，浏览下钻用） */
@Getter
@Setter
@Entity
@Table(name = "geo_csc_city")
public class GeoCscCityEntity {

    @Id
    @Column(name = "csc_id")
    private Integer cscId;

    @Column(name = "country_iso2", nullable = false, length = 2)
    private String countryIso2;

    @Column(name = "state_csc_id")
    private Integer stateCscId;

    @Column(name = "name_en", nullable = false, length = 128)
    private String nameEn;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    private Long population;

    @Column(length = 64)
    private String timezone;

    @Column(name = "place_type", length = 32)
    private String placeType;
}
