package com.freetravel.modules.resource.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "poi")
public class PoiEntity {

    @Id
    @Column(length = 32)
    private String id;

    @Column(nullable = false, length = 16)
    private String cityId;

    @Column(nullable = false, length = 128)
    private String nameCn;

    @Column(length = 128)
    private String nameEn;

    @Column(length = 1024)
    private String tagsJson;

    private BigDecimal lat;
    private BigDecimal lng;

    @Column(length = 1024)
    private String brief;
}
