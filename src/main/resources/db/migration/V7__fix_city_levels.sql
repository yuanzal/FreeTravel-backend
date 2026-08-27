-- 修复 V4 城市被 DEFAULT level=COUNTRY 误标；补城市介绍

-- 凡 parent 为国家且自身误标为 COUNTRY 的，更正为 CITY
UPDATE destination child
INNER JOIN destination parent ON child.parent_id = parent.id AND parent.level = 'COUNTRY'
SET child.level = 'CITY',
    child.population_tier = IF(child.population_tier = 'NORMAL', 'HOT', child.population_tier)
WHERE child.level = 'COUNTRY';

UPDATE destination SET level = 'CITY', population_tier = 'HOT' WHERE id IN ('PAR', 'ZRH');

UPDATE destination SET intro_md = '尼斯位于蔚蓝海岸，以海滩、老城与尼斯狂欢节闻名，适合作为法国南部慢旅行站点。'
    WHERE id = 'NCE';
UPDATE destination SET intro_md = '里昂是法国美食之都，老城与丝绸博物馆值得 1–2 日停留。'
    WHERE id = 'LYS';
UPDATE destination SET intro_md = '日内瓦坐拥莱芒湖与国际组织总部，适合城市漫步与湖区短途。'
    WHERE id = 'GVA';
UPDATE destination SET intro_md = '罗马汇聚古罗马遗址与文艺复兴艺术，斗兽场、万神殿与梵蒂冈是经典线路。'
    WHERE id = 'ROM';
UPDATE destination SET intro_md = '东京是日本首都，传统寺庙与现代商圈并存，美食与购物选择极多。'
    WHERE id = 'TYO';
UPDATE destination SET intro_md = '曼谷是泰国首都，寺庙、夜市与湄南河构成入门体验。'
    WHERE id = 'BKK';

UPDATE destination SET search_text = CONCAT(name_cn, ' ', name_en, ' ', id)
    WHERE id IN ('NCE', 'LYS', 'GVA', 'ROM', 'TYO', 'BKK');
