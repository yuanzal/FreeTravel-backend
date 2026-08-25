package com.freetravel.modules.user.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(name = "user_preference")
public class UserPreferenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    /** 护照国 ISO，如 CHN */
    @Column(length = 8)
    private String passportCountry;

    /** JSON：节奏/主题/预算等偏好 */
    /** MySQL 侧由 Flyway 建为 JSON；实体用 String 存序列化内容 */
    @Column(length = 4000)
    private String preferenceJson;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
