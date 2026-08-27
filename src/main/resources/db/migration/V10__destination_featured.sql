-- M8 · 热门国家「推荐」城市标记
ALTER TABLE destination
    ADD COLUMN featured TINYINT(1) NOT NULL DEFAULT 0 AFTER timezone;

CREATE INDEX idx_destination_parent_featured ON destination (parent_id, featured);
