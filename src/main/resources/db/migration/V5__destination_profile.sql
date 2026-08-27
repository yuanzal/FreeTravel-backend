-- M8 · 扩展 destination 分级 Profile 字段

ALTER TABLE destination
    ADD COLUMN level VARCHAR(16) NOT NULL DEFAULT 'COUNTRY' AFTER hot_rank,
    ADD COLUMN iso_code VARCHAR(8) NULL AFTER level,
    ADD COLUMN population_tier VARCHAR(16) NOT NULL DEFAULT 'NORMAL' AFTER iso_code,
    ADD COLUMN intro_md TEXT NULL AFTER population_tier,
    ADD COLUMN travel_tips_md TEXT NULL AFTER intro_md,
    ADD COLUMN data_source VARCHAR(16) NOT NULL DEFAULT 'SEED' AFTER travel_tips_md,
    ADD COLUMN search_text VARCHAR(512) NULL AFTER data_source;

CREATE INDEX idx_destination_level ON destination (level);
CREATE INDEX idx_destination_continent_level ON destination (continent, level);
CREATE INDEX idx_destination_parent ON destination (parent_id);

-- 回填阶段 1 种子
UPDATE destination SET level = 'CONTINENT' WHERE id = 'EUR';
UPDATE destination SET level = 'COUNTRY', population_tier = 'HOT'
    WHERE id IN ('FRA', 'CHE', 'ITA', 'JPN', 'THA');
UPDATE destination SET level = 'CITY', population_tier = 'HOT'
    WHERE id IN ('PAR', 'ZRH');

UPDATE destination SET parent_id = 'ASIA' WHERE id IN ('JPN', 'THA') AND parent_id IS NULL;

UPDATE destination SET search_text = CONCAT(name_cn, ' ', name_en, ' ', id);

UPDATE destination SET intro_md = '法国以浪漫与艺术闻名，巴黎是欧洲文化之都，南部普罗旺斯与蔚蓝海岸适合慢旅行。'
    WHERE id = 'FRA';
UPDATE destination SET intro_md = '瑞士以阿尔卑斯山景与精密交通著称，苏黎世与因特拉肯是经典中转站。'
    WHERE id = 'CHE';
UPDATE destination SET intro_md = '意大利汇聚古罗马遗迹、文艺复兴艺术与地中海美食，罗马、佛罗伦萨、威尼斯各有趣味。'
    WHERE id = 'ITA';
UPDATE destination SET intro_md = '日本融合传统与现代，东京、京都、大阪各具特色，四季分明适合多次到访。'
    WHERE id = 'JPN';
UPDATE destination SET intro_md = '泰国以热带海滩、佛教文化与性价比著称，曼谷与清迈是入门首选。'
    WHERE id = 'THA';
UPDATE destination SET intro_md = '巴黎是法国首都，卢浮宫、埃菲尔铁塔与塞纳河构成经典城市线。'
    WHERE id = 'PAR';
UPDATE destination SET intro_md = '苏黎世是瑞士最大城市，湖畔老城与艺术馆适合 1–2 日停留。'
    WHERE id = 'ZRH';

UPDATE destination SET travel_tips_md = '申根区建议提前 15 个工作日预约签证；旺季博物馆需网上预约。'
    WHERE id IN ('FRA', 'CHE', 'ITA', 'PAR', 'ZRH');
UPDATE destination SET travel_tips_md = '日本铁路通票需出发前购买；热门餐厅建议提前预约。'
    WHERE id = 'JPN';
UPDATE destination SET travel_tips_md = '泰国雨季（5–10 月）注意海岛交通；尊重寺庙着装要求。'
    WHERE id = 'THA';

-- 补全大洲节点（EUR 已存在）
INSERT INTO destination (id, name_cn, name_en, continent, parent_id, level, population_tier, data_source, search_text, tags_json, hot, hot_rank)
VALUES
('ASIA', '亚洲', 'Asia', 'ASIA', NULL, 'CONTINENT', 'NORMAL', 'SEED', '亚洲 Asia ASIA', '["大洲"]', 0, NULL),
('NOAM', '北美洲', 'North America', 'NORTH_AMERICA', NULL, 'CONTINENT', 'NORMAL', 'SEED', '北美洲 North America NOAM', '["大洲"]', 0, NULL),
('SOAM', '南美洲', 'South America', 'SOUTH_AMERICA', NULL, 'CONTINENT', 'NORMAL', 'SEED', '南美洲 South America SOAM', '["大洲"]', 0, NULL),
('AFR', '非洲', 'Africa', 'AFRICA', NULL, 'CONTINENT', 'NORMAL', 'SEED', '非洲 Africa AFR', '["大洲"]', 0, NULL),
('OCE', '大洋洲', 'Oceania', 'OCEANIA', NULL, 'CONTINENT', 'NORMAL', 'SEED', '大洋洲 Oceania OCE', '["大洲"]', 0, NULL)
ON DUPLICATE KEY UPDATE level = VALUES(level), search_text = VALUES(search_text);

UPDATE destination SET level = 'CONTINENT', search_text = CONCAT(name_cn, ' ', name_en, ' ', id) WHERE id = 'EUR';
