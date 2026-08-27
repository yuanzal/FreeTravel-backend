-- M6 补强：多城市 + 更多 POI，避免真 LLM 候选过少导致行程「重复/怪异」

INSERT INTO destination (id, name_cn, name_en, continent, parent_id, cover_image_url, tags_json, hot, hot_rank)
SELECT 'NCE', '尼斯', 'Nice', 'EUROPE', 'FRA',
       'https://images.unsplash.com/photo-1533104816931-20fa691ff6ca?w=1200',
       '["海滩","浪漫"]', 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM destination WHERE id = 'NCE');

INSERT INTO destination (id, name_cn, name_en, continent, parent_id, cover_image_url, tags_json, hot, hot_rank)
SELECT 'LYS', '里昂', 'Lyon', 'EUROPE', 'FRA',
       'https://images.unsplash.com/photo-1524396309943-e03f5249f002?w=1200',
       '["美食","历史"]', 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM destination WHERE id = 'LYS');

INSERT INTO destination (id, name_cn, name_en, continent, parent_id, cover_image_url, tags_json, hot, hot_rank)
SELECT 'GVA', '日内瓦', 'Geneva', 'EUROPE', 'CHE',
       'https://images.unsplash.com/photo-1527004013197-933c4bb611b3?w=1200',
       '["湖","国际"]', 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM destination WHERE id = 'GVA');

INSERT INTO destination (id, name_cn, name_en, continent, parent_id, cover_image_url, tags_json, hot, hot_rank)
SELECT 'ROM', '罗马', 'Rome', 'EUROPE', 'ITA',
       'https://images.unsplash.com/photo-1552832230-c0197dd311b5?w=1200',
       '["历史","艺术"]', 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM destination WHERE id = 'ROM');

INSERT INTO destination (id, name_cn, name_en, continent, parent_id, cover_image_url, tags_json, hot, hot_rank)
SELECT 'TYO', '东京', 'Tokyo', 'ASIA', 'JPN',
       'https://images.unsplash.com/photo-1540959733332-eab4deabeeaf?w=1200',
       '["城市","美食"]', 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM destination WHERE id = 'TYO');

INSERT INTO destination (id, name_cn, name_en, continent, parent_id, cover_image_url, tags_json, hot, hot_rank)
SELECT 'BKK', '曼谷', 'Bangkok', 'ASIA', 'THA',
       'https://images.unsplash.com/photo-1563492065599-3520f775eeed?w=1200',
       '["寺庙","美食"]', 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM destination WHERE id = 'BKK');

-- 巴黎补点
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_versailles', 'PAR', '凡尔赛宫', 'Palace of Versailles', '["历史","宫殿"]', 48.804865, 2.120355, '法兰西王室宫殿与花园'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_versailles');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_seine', 'PAR', '塞纳河游船', 'Seine River Cruise', '["浪漫","休闲"]', 48.858844, 2.347000, '夜游塞纳河'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_seine');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_marais', 'PAR', '玛黑区', 'Le Marais', '["街区","购物"]', 48.857500, 2.358800, '时尚与历史街区'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_marais');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_luxembourg', 'PAR', '卢森堡公园', 'Jardin du Luxembourg', '["自然","休闲"]', 48.846222, 2.337160, '巴黎人气公园'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_luxembourg');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_arc', 'PAR', '凯旋门', 'Arc de Triomphe', '["地标","历史"]', 48.873792, 2.295028, '香榭丽舍尽头'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_arc');

-- 尼斯
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_promenade', 'NCE', '英格兰人散步大道', 'Promenade des Anglais', '["海滩","休闲"]', 43.695100, 7.265600, '尼斯滨海大道'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_promenade');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_vieuxnice', 'NCE', '尼斯老城', 'Vieux Nice', '["美食","街区"]', 43.697000, 7.276000, '彩色老街与市集'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_vieuxnice');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_colline', 'NCE', '城堡山', 'Colline du Château', '["自然","观景"]', 43.695600, 7.279600, '俯瞰尼斯湾'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_colline');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_matisse', 'NCE', '马蒂斯美术馆', 'Musée Matisse', '["艺术","博物馆"]', 43.719400, 7.252700, '马蒂斯作品馆'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_matisse');

-- 里昂
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_vieuxlyon', 'LYS', '里昂老城', 'Vieux Lyon', '["历史","街区"]', 45.762500, 4.827800, '世界遗产老城'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_vieuxlyon');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_fourviere', 'LYS', '富维耶圣母院', 'Basilica of Notre-Dame de Fourvière', '["历史","建筑"]', 45.762200, 4.822600, '山顶教堂'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_fourviere');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_confluence', 'LYS', '合流博物馆', 'Musée des Confluences', '["博物馆","现代"]', 45.732600, 4.818400, '当代科学与社会博物馆'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_confluence');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_bellecour', 'LYS', '贝勒库尔广场', 'Place Bellecour', '["城市","地标"]', 45.757800, 4.832000, '里昂中心大广场'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_bellecour');

-- 苏黎世补点
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_grossmunster', 'ZRH', '大教堂', 'Grossmünster', '["历史","建筑"]', 47.370100, 8.544100, '苏黎世标志双塔'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_grossmunster');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_fraumunster', 'ZRH', '修女院教堂', 'Fraumünster', '["艺术","建筑"]', 47.369800, 8.541200, '夏加尔彩窗'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_fraumunster');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_linde', 'ZRH', '林登霍夫', 'Lindenhof', '["自然","观景"]', 47.373000, 8.541000, '老城观景丘'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_linde');

-- 日内瓦
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_jetdeau', 'GVA', '大喷泉', 'Jet d''Eau', '["地标","湖"]', 46.207400, 6.155900, '日内瓦湖标志'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_jetdeau');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_oldgeneva', 'GVA', '日内瓦老城', 'Old Town Geneva', '["历史","街区"]', 46.201000, 6.148500, '圣皮埃尔大教堂周边'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_oldgeneva');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_un', 'GVA', '万国宫', 'Palais des Nations', '["国际","建筑"]', 46.226600, 6.140600, '联合国欧洲总部'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_un');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_botanic', 'GVA', '植物园', 'Conservatory and Botanical Garden', '["自然","休闲"]', 46.225000, 6.146000, '湖畔植物园'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_botanic');

-- 罗马
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_colosseum', 'ROM', '斗兽场', 'Colosseum', '["历史","地标"]', 41.890210, 12.492231, '古罗马竞技场'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_colosseum');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_vatican', 'ROM', '梵蒂冈博物馆', 'Vatican Museums', '["艺术","博物馆"]', 41.906487, 12.453641, '西斯廷礼拜堂'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_vatican');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_trevi', 'ROM', '特雷维喷泉', 'Trevi Fountain', '["地标","浪漫"]', 41.900916, 12.483312, '许愿喷泉'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_trevi');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_pantheon', 'ROM', '万神殿', 'Pantheon', '["历史","建筑"]', 41.898611, 12.476944, '古罗马神庙'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_pantheon');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_spanish', 'ROM', '西班牙台阶', 'Spanish Steps', '["地标","街区"]', 41.905990, 12.482650, '花阶广场'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_spanish');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_forum', 'ROM', '古罗马广场', 'Roman Forum', '["历史","遗址"]', 41.892462, 12.485327, '帝国中心遗址'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_forum');

-- 东京
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_sensoji', 'TYO', '浅草寺', 'Sensō-ji', '["寺庙","历史"]', 35.714765, 139.796655, '东京最古老寺庙'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_sensoji');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_skytree', 'TYO', '晴空塔', 'Tokyo Skytree', '["地标","观景"]', 35.710063, 139.810700, '东京制高点'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_skytree');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_meiji', 'TYO', '明治神宫', 'Meiji Shrine', '["寺庙","自然"]', 35.676398, 139.699330, '原宿旁神社'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_meiji');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_shibuya', 'TYO', '涩谷十字路口', 'Shibuya Crossing', '["城市","地标"]', 35.659500, 139.700500, '世界知名路口'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_shibuya');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_teamlab', 'TYO', 'teamLab Planets', 'teamLab Planets', '["艺术","现代"]', 35.644000, 139.794000, '沉浸式数字艺术'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_teamlab');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_tsukiji', 'TYO', '丰洲市场', 'Toyosu Market', '["美食","市场"]', 35.645000, 139.771000, '海鲜与寿司'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_tsukiji');

-- 曼谷
INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_grandpalace', 'BKK', '大皇宫', 'Grand Palace', '["历史","寺庙"]', 13.750000, 100.491400, '泰国王室宫殿'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_grandpalace');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_watpho', 'BKK', '卧佛寺', 'Wat Pho', '["寺庙","历史"]', 13.746500, 100.493000, '巨大卧佛'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_watpho');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_watarka', 'BKK', '郑王庙', 'Wat Arun', '["寺庙","地标"]', 13.743700, 100.488800, '湄南河畔佛塔'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_watarka');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_chatuchak', 'BKK', '恰图恰周末市场', 'Chatuchak Weekend Market', '["购物","美食"]', 13.799900, 100.550300, '大型露天市集'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_chatuchak');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_iconsiam', 'BKK', 'Iconsiam', 'ICONSIAM', '["购物","现代"]', 13.726500, 100.510000, '滨河综合体'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_iconsiam');

INSERT INTO poi (id, city_id, name_cn, name_en, tags_json, lat, lng, brief)
SELECT 'poi_khaosan', 'BKK', '考山路', 'Khao San Road', '["街区","夜生活"]', 13.758800, 100.497200, '背包客街区'
WHERE NOT EXISTS (SELECT 1 FROM poi WHERE id = 'poi_khaosan');
