-- M2：补封面图 + CHN 对其余热门国签证（不影响已写入的 FRA/CHE）

UPDATE destination
SET cover_image_url = 'https://images.unsplash.com/photo-1515542622106-78bda8ba0e5b?w=1200'
WHERE id = 'ITA' AND (cover_image_url IS NULL OR cover_image_url = '');

UPDATE destination
SET cover_image_url = 'https://images.unsplash.com/photo-1540959733332-eab4deabeeaf?w=1200'
WHERE id = 'JPN' AND (cover_image_url IS NULL OR cover_image_url = '');

UPDATE destination
SET cover_image_url = 'https://images.unsplash.com/photo-1552465011-b4e21bf6e79a?w=1200'
WHERE id = 'THA' AND (cover_image_url IS NULL OR cover_image_url = '');

UPDATE destination
SET cover_image_url = 'https://images.unsplash.com/photo-1502602898657-3e91760cbb34?w=1200'
WHERE id = 'PAR' AND (cover_image_url IS NULL OR cover_image_url = '');

UPDATE destination
SET cover_image_url = 'https://images.unsplash.com/photo-1527668752968-14dc70d2b8d6?w=1200'
WHERE id = 'ZRH' AND (cover_image_url IS NULL OR cover_image_url = '');

INSERT INTO visa_policy (passport_country, destination_id, policy_type, difficulty_level, processing_days, brief_requirement)
SELECT 'CHN', 'ITA', 'SCHENGEN_VISA', 3, 15, '需申根短期签证，可与法国、瑞士行程一并申请'
WHERE NOT EXISTS (
    SELECT 1 FROM visa_policy WHERE passport_country = 'CHN' AND destination_id = 'ITA'
);

INSERT INTO visa_policy (passport_country, destination_id, policy_type, difficulty_level, processing_days, brief_requirement)
SELECT 'CHN', 'JPN', 'VISA_REQUIRED', 4, 7, '需提前办理日本旅游签证，准备行程与在职证明'
WHERE NOT EXISTS (
    SELECT 1 FROM visa_policy WHERE passport_country = 'CHN' AND destination_id = 'JPN'
);

INSERT INTO visa_policy (passport_country, destination_id, policy_type, difficulty_level, processing_days, brief_requirement)
SELECT 'CHN', 'THA', 'VISA_EXEMPT', 1, 0, '符合条件可免签入境（以最新口岸政策为准）'
WHERE NOT EXISTS (
    SELECT 1 FROM visa_policy WHERE passport_country = 'CHN' AND destination_id = 'THA'
);
