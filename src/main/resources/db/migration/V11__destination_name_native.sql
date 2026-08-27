-- destination 增加 CSC native 名（本地官方写法），列表与系统语言名双显
-- 幂等：列已存在则跳过（便于手工 ALTER 后再跑 Flyway）
SET @col_exists := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'destination'
      AND COLUMN_NAME = 'name_native'
);
SET @ddl := IF(
    @col_exists = 0,
    'ALTER TABLE destination ADD COLUMN name_native VARCHAR(128) NULL AFTER name_en',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
