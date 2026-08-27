-- M8 · DR5HN (Countries States Cities) 参考表 + destination 地理扩展
-- 全量 city 数据由 scripts/import-dr5hn.mjs 离线灌入，禁止在此文件写大量 INSERT

-- destination 列扩展
ALTER TABLE destination
    MODIFY COLUMN name_cn VARCHAR(128) NOT NULL,
    MODIFY COLUMN name_en VARCHAR(128) NOT NULL,
    ADD COLUMN external_source VARCHAR(16) NULL AFTER search_text,
    ADD COLUMN external_id VARCHAR(32) NULL AFTER external_source,
    ADD COLUMN latitude DECIMAL(10,7) NULL AFTER external_id,
    ADD COLUMN longitude DECIMAL(10,7) NULL AFTER latitude,
    ADD COLUMN timezone VARCHAR(64) NULL AFTER longitude;

CREATE UNIQUE INDEX uk_dest_external ON destination (external_source, external_id);

-- CSC 国家参考表
CREATE TABLE geo_csc_country (
    csc_id      INT PRIMARY KEY,
    iso2        CHAR(2) NOT NULL,
    iso3        CHAR(3) NOT NULL,
    name_en     VARCHAR(128) NOT NULL,
    name_zh     VARCHAR(128) NULL,
    region      VARCHAR(64) NULL,
    capital     VARCHAR(128) NULL,
    population  BIGINT NULL,
    latitude    DECIMAL(10,7) NULL,
    longitude   DECIMAL(10,7) NULL,
    INDEX idx_geo_csc_country_iso3 (iso3),
    INDEX idx_geo_csc_country_iso2 (iso2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- CSC 州/省参考表
CREATE TABLE geo_csc_state (
    csc_id        INT PRIMARY KEY,
    country_iso2  CHAR(2) NOT NULL,
    state_code    VARCHAR(16) NULL,
    name_en       VARCHAR(128) NOT NULL,
    latitude      DECIMAL(10,7) NULL,
    longitude     DECIMAL(10,7) NULL,
    INDEX idx_geo_csc_state_country (country_iso2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- CSC 城市参考表（全量，由 import-dr5hn.mjs 灌入）
CREATE TABLE geo_csc_city (
    csc_id        INT PRIMARY KEY,
    country_iso2  CHAR(2) NOT NULL,
    state_csc_id  INT NULL,
    name_en       VARCHAR(128) NOT NULL,
    latitude      DECIMAL(10,7) NOT NULL,
    longitude     DECIMAL(10,7) NOT NULL,
    population    BIGINT NULL,
    timezone      VARCHAR(64) NULL,
    INDEX idx_geo_csc_city_country (country_iso2),
    INDEX idx_geo_csc_city_state (state_csc_id),
    FULLTEXT INDEX ft_geo_csc_city_name (name_en)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
