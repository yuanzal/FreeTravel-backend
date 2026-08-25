-- FreeTravel MySQL schema (modular monolith MVP)

CREATE TABLE IF NOT EXISTS `user` (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    email         VARCHAR(128) NULL,
    created_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_preference (
    id               BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id          BIGINT      NOT NULL UNIQUE,
    passport_country VARCHAR(8)  NULL,
    preference_json  JSON        NULL,
    updated_at       TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS destination (
    id               VARCHAR(16) PRIMARY KEY,
    name_cn          VARCHAR(64)  NOT NULL,
    name_en          VARCHAR(64)  NOT NULL,
    continent        VARCHAR(32)  NOT NULL,
    parent_id        VARCHAR(16)  NULL,
    cover_image_url  VARCHAR(512) NULL,
    tags_json        JSON         NULL,
    hot              TINYINT(1)   NOT NULL DEFAULT 0,
    hot_rank         INT          NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS poi (
    id         VARCHAR(32) PRIMARY KEY,
    city_id    VARCHAR(16)  NOT NULL,
    name_cn    VARCHAR(128) NOT NULL,
    name_en    VARCHAR(128) NULL,
    tags_json  JSON         NULL,
    lat        DECIMAL(10,7) NULL,
    lng        DECIMAL(10,7) NULL,
    brief      VARCHAR(1024) NULL,
    INDEX idx_poi_city (city_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS visa_policy (
    id                 BIGINT PRIMARY KEY AUTO_INCREMENT,
    passport_country   VARCHAR(8)  NOT NULL,
    destination_id     VARCHAR(16) NOT NULL,
    policy_type        VARCHAR(32) NOT NULL,
    difficulty_level   INT         NULL,
    processing_days    INT         NULL,
    brief_requirement  VARCHAR(512) NULL,
    UNIQUE KEY uk_visa (passport_country, destination_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS travel_route (
    id            VARCHAR(32) PRIMARY KEY,
    user_id       BIGINT       NULL,
    version       INT          NOT NULL DEFAULT 1,
    title         VARCHAR(128) NULL,
    payload       JSON         NOT NULL,
    agent_task_id VARCHAR(32)  NULL,
    generated_by  VARCHAR(32)  NULL,
    created_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX idx_route_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS agent_task (
    id                 VARCHAR(32) PRIMARY KEY,
    status             VARCHAR(16)  NOT NULL,
    conversation_id    VARCHAR(32)  NULL,
    user_id            BIGINT       NULL,
    request_json       JSON         NULL,
    route_id           VARCHAR(32)  NULL,
    enrichment_status  VARCHAR(16)  NULL,
    error_code         VARCHAR(32)  NULL,
    error_message      VARCHAR(512) NULL,
    created_at         TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS agent_trace_event (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_id      VARCHAR(32)  NOT NULL,
    step         VARCHAR(32)  NOT NULL,
    event_type   VARCHAR(16)  NULL,
    payload_json JSON         NULL,
    created_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_trace_task (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
