-- M8 · geo_csc_city 补充 place_type（CSC CSV type 字段，用于过滤 adm1/adm2）
ALTER TABLE geo_csc_city
    ADD COLUMN place_type VARCHAR(32) NULL AFTER timezone;

CREATE INDEX idx_geo_csc_city_type ON geo_csc_city (place_type);
