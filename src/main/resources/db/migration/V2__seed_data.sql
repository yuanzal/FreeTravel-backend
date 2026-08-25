-- 种子：法/瑞 + 巴黎/苏黎世 POI + CHN 签证（M2 验收）

INSERT INTO destination (id, name_cn, name_en, continent, parent_id, cover_image_url, tags_json, hot, hot_rank) VALUES
('EUR', '欧洲', 'Europe', 'EUROPE', NULL, NULL, '["大洲"]', 0, NULL),
('FRA', '法国', 'France', 'EUROPE', 'EUR', 'https://images.unsplash.com/photo-1502602898657-3e91760cbb34', '["浪漫","艺术"]', 1, 1),
('CHE', '瑞士', 'Switzerland', 'EUROPE', 'EUR', 'https://images.unsplash.com/photo-1527668752968-14dc70d2b8d6', '["自然","雪山"]', 1, 2),
('ITA', '意大利', 'Italy', 'EUROPE', 'EUR', NULL, '["美食","艺术"]', 1, 3),
('JPN', '日本', 'Japan', 'ASIA', NULL, NULL, '["美食","城市"]', 1, 4),
('THA', '泰国', 'Thailand', 'ASIA', NULL, NULL, '["海滩","美食"]', 1, 5),
('PAR', '巴黎', 'Paris', 'EUROPE', 'FRA', NULL, '["艺术","浪漫"]', 0, NULL),
('ZRH', '苏黎世', 'Zurich', 'EUROPE', 'CHE', NULL, '["城市","自然"]', 0, NULL);

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief) VALUES
('poi_louvre', 'PAR', '卢浮宫', 'Louvre Museum', '["艺术","博物馆"]', 48.860611, 2.337644, '世界著名艺术博物馆'),
('poi_eiffel', 'PAR', '埃菲尔铁塔', 'Eiffel Tower', '["地标","浪漫"]', 48.858370, 2.294481, '巴黎地标'),
('poi_orsay', 'PAR', '奥赛博物馆', 'Musée d''Orsay', '["艺术","博物馆"]', 48.859961, 2.326561, '印象派珍藏'),
('poi_notredame', 'PAR', '巴黎圣母院', 'Notre-Dame', '["历史","建筑"]', 48.852968, 2.349902, '哥特式教堂'),
('poi_montmartre', 'PAR', '蒙马特', 'Montmartre', '["艺术","街区"]', 48.886704, 2.343104, '艺术家街区'),
('poi_seefeld', 'ZRH', '苏黎世湖', 'Lake Zurich', '["自然","湖"]', 47.366667, 8.550000, '湖畔散步'),
('poi_oldtown', 'ZRH', '苏黎世老城', 'Zurich Old Town', '["历史","街区"]', 47.371741, 8.542329, '中世纪街巷'),
('poi_kunsthaus', 'ZRH', '苏黎世美术馆', 'Kunsthaus Zurich', '["艺术","博物馆"]', 47.370278, 8.548056, '现代艺术'),
('poi_uethliberg', 'ZRH', '于特里贝格', 'Uetliberg', '["自然","徒步"]', 47.349444, 8.491389, '城市后山观景'),
('poi_bahnhof', 'ZRH', '班霍夫大街', 'Bahnhofstrasse', '["购物","城市"]', 47.375556, 8.539167, '主要购物街');

INSERT INTO visa_policy (passport_country, destination_id, policy_type, difficulty_level, processing_days, brief_requirement) VALUES
('CHN', 'FRA', 'SCHENGEN_VISA', 3, 15, '需申根短期签证，准备行程单与财力证明'),
('CHN', 'CHE', 'SCHENGEN_VISA', 3, 15, '需申根短期签证，可与法国行程一并申请');
