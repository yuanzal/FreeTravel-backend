package com.freetravel.modules.geo.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "destination")
public class DestinationEntity {

    @Id
    @Column(length = 16)
    private String id;

    @Column(nullable = false, length = 64)
    private String nameCn;

    @Column(nullable = false, length = 64)
    private String nameEn;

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
}
