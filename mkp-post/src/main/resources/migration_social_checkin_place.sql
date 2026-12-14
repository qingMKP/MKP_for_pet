-- ============================================================
-- 社交广场子业务：打卡挑战 + 宠物友好地图
-- 目标库：mkp_db
-- 执行方式：连接 MySQL 后 source 本文件（可重复执行）
-- 说明：种子数据只做演示，地点信息不代表真实商户资质
-- ============================================================

-- ------------------------------------------------------------
-- 1. 打卡挑战
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `mkp_challenge` (
    `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '挑战ID',
    `code`              VARCHAR(40)  NOT NULL                COMMENT '挑战编码（唯一）',
    `title`             VARCHAR(60)  NOT NULL                COMMENT '挑战名称',
    `subtitle`          VARCHAR(120) DEFAULT NULL            COMMENT '副标题',
    `category`          VARCHAR(20)  NOT NULL DEFAULT 'care' COMMENT '分类：walk/feed/weight/care',
    `icon`              VARCHAR(16)  NOT NULL DEFAULT '🐾'   COMMENT '图标（emoji）',
    `target_days`       INT          NOT NULL DEFAULT 7      COMMENT '目标天数',
    `description`       VARCHAR(500) DEFAULT NULL            COMMENT '挑战说明',
    `participant_count` INT          NOT NULL DEFAULT 0      COMMENT '参与人数',
    `sort`              INT          NOT NULL DEFAULT 0      COMMENT '排序（越小越前）',
    `status`            TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1=上架，0=下架',
    `deleted`           TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    `create_time`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_challenge_code` (`code`),
    KEY `idx_challenge_status` (`status`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='打卡挑战定义';

CREATE TABLE IF NOT EXISTS `mkp_challenge_participant` (
    `id`                 BIGINT   NOT NULL AUTO_INCREMENT COMMENT '参与记录ID',
    `challenge_id`       BIGINT   NOT NULL                COMMENT '挑战ID',
    `user_id`            BIGINT   NOT NULL                COMMENT '用户ID',
    `streak`             INT      NOT NULL DEFAULT 0      COMMENT '当前连续天数',
    `max_streak`         INT      NOT NULL DEFAULT 0      COMMENT '最长连续天数',
    `total_count`        INT      NOT NULL DEFAULT 0      COMMENT '累计打卡次数',
    `last_checkin_date`  DATE     DEFAULT NULL            COMMENT '最后一次打卡日期',
    `create_time`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_participant_challenge_user` (`challenge_id`, `user_id`),
    KEY `idx_participant_rank` (`challenge_id`, `total_count`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='打卡挑战参与记录';

CREATE TABLE IF NOT EXISTS `mkp_checkin_record` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '打卡记录ID',
    `challenge_id` BIGINT       NOT NULL                COMMENT '挑战ID',
    `user_id`      BIGINT       NOT NULL                COMMENT '用户ID',
    `checkin_date` DATE         NOT NULL                COMMENT '打卡日期',
    `content`      VARCHAR(500) DEFAULT NULL            COMMENT '打卡内容',
    `images`       VARCHAR(1000) DEFAULT NULL           COMMENT '图片URL，逗号分隔',
    `post_id`      BIGINT       DEFAULT NULL            COMMENT '同步到广场生成的帖子ID',
    `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_checkin_user_challenge_date` (`user_id`, `challenge_id`, `checkin_date`),
    KEY `idx_checkin_challenge_date` (`challenge_id`, `checkin_date`),
    KEY `idx_checkin_user_date` (`user_id`, `checkin_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='每日打卡记录';

CREATE TABLE IF NOT EXISTS `mkp_badge` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '徽章ID',
    `code`        VARCHAR(40)  NOT NULL                COMMENT '徽章编码（唯一）',
    `name`        VARCHAR(40)  NOT NULL                COMMENT '徽章名称',
    `icon`        VARCHAR(16)  NOT NULL DEFAULT '🏅'   COMMENT '图标（emoji）',
    `rule_type`   VARCHAR(16)  NOT NULL DEFAULT 'streak' COMMENT '规则：streak=连续天数，total=累计次数',
    `threshold`   INT          NOT NULL DEFAULT 7      COMMENT '达成阈值',
    `description` VARCHAR(200) DEFAULT NULL            COMMENT '徽章说明',
    `sort`        INT          NOT NULL DEFAULT 0      COMMENT '排序',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_badge_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='打卡徽章定义';

CREATE TABLE IF NOT EXISTS `mkp_user_badge` (
    `id`           BIGINT   NOT NULL AUTO_INCREMENT COMMENT '用户徽章ID',
    `user_id`      BIGINT   NOT NULL                COMMENT '用户ID',
    `badge_id`     BIGINT   NOT NULL                COMMENT '徽章ID',
    `challenge_id` BIGINT   DEFAULT NULL            COMMENT '触发徽章的挑战ID',
    `create_time`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '获得时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_badge` (`user_id`, `badge_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户已获得徽章';

-- ------------------------------------------------------------
-- 2. 宠物友好地图
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `mkp_place` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '地点ID',
    `name`         VARCHAR(100)  NOT NULL                COMMENT '地点名称',
    `category`     VARCHAR(20)   NOT NULL DEFAULT 'park' COMMENT '分类：restaurant/park/hotel/hospital/mall',
    `city`         VARCHAR(40)   NOT NULL DEFAULT ''     COMMENT '城市',
    `district`     VARCHAR(40)   DEFAULT NULL            COMMENT '行政区',
    `address`      VARCHAR(200)  DEFAULT NULL            COMMENT '详细地址',
    `lng`          DECIMAL(10,6) NOT NULL                COMMENT '经度',
    `lat`          DECIMAL(10,6) NOT NULL                COMMENT '纬度',
    `pet_policy`   VARCHAR(500)  DEFAULT NULL            COMMENT '宠物政策说明',
    `allow_indoor` TINYINT       NOT NULL DEFAULT 0      COMMENT '是否可进室内',
    `need_leash`   TINYINT       NOT NULL DEFAULT 1      COMMENT '是否必须牵绳',
    `has_pet_area` TINYINT       NOT NULL DEFAULT 0      COMMENT '是否有宠物专区',
    `cover_image`  VARCHAR(500)  DEFAULT NULL            COMMENT '封面图URL',
    `rating`       DECIMAL(2,1)  NOT NULL DEFAULT 0.0    COMMENT '综合评分（0-5）',
    `visit_count`  INT           NOT NULL DEFAULT 0      COMMENT '去过人数',
    `report_count` INT           NOT NULL DEFAULT 0      COMMENT '被纠错次数',
    `source`       VARCHAR(16)   NOT NULL DEFAULT 'official' COMMENT '来源：official/ugc',
    `status`       TINYINT       NOT NULL DEFAULT 1      COMMENT '状态：1=展示，0=待复核，2=下架',
    `create_user`  BIGINT        DEFAULT NULL            COMMENT '提交用户（UGC）',
    `deleted`      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    `create_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_place_geo` (`city`, `lat`, `lng`),
    KEY `idx_place_category` (`category`, `status`),
    KEY `idx_place_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='宠物友好地点';

CREATE TABLE IF NOT EXISTS `mkp_place_report` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '纠错ID',
    `place_id`    BIGINT       NOT NULL                COMMENT '地点ID',
    `user_id`     BIGINT       NOT NULL                COMMENT '提交用户',
    `reason`      VARCHAR(40)  NOT NULL DEFAULT 'info' COMMENT '原因：info=信息有误，closed=已停业，pet=不让带宠，other=其他',
    `detail`      VARCHAR(500) DEFAULT NULL            COMMENT '补充说明',
    `status`      TINYINT      NOT NULL DEFAULT 0      COMMENT '处理状态：0=待处理，1=已处理',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
    PRIMARY KEY (`id`),
    KEY `idx_report_place` (`place_id`),
    KEY `idx_report_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='地点纠错记录';

CREATE TABLE IF NOT EXISTS `mkp_place_visit` (
    `id`         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '足迹ID',
    `place_id`   BIGINT   NOT NULL                COMMENT '地点ID',
    `user_id`    BIGINT   NOT NULL                COMMENT '用户ID',
    `visit_date` DATE     NOT NULL                COMMENT '到访日期',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_place_visit` (`place_id`, `user_id`, `visit_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='地点到访足迹';

-- 名称+城市唯一索引：保证下面的种子数据可重复执行
-- （CREATE TABLE IF NOT EXISTS 不会给已存在的老表补索引，所以单独判断一次）
SET @idx_exists := (
    SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'mkp_place' AND index_name = 'uk_place_name'
);
SET @idx_sql := IF(@idx_exists = 0,
    'ALTER TABLE `mkp_place` ADD UNIQUE KEY `uk_place_name` (`name`, `city`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql;
EXECUTE idx_stmt;
DEALLOCATE PREPARE idx_stmt;

-- ------------------------------------------------------------
-- 3. 种子数据：挑战 / 徽章
-- ------------------------------------------------------------
INSERT INTO `mkp_challenge`
    (`code`, `title`, `subtitle`, `category`, `icon`, `target_days`, `description`, `sort`)
VALUES
    ('walk-30', '每日遛狗 30 天', '一天两次，风雨无阻', 'walk', '🐕', 30, '每天带狗出门散步并打卡，记录路线与心情。连续打卡会累计连续天数。', 10),
    ('feed-21', '科学喂养 21 天', '定时定量，告别随手喂', 'feed', '🍚', 21, '按体重与年龄定时定量喂食，连续 21 天养成规律。', 20),
    ('weight-12', '体重周记 12 周', '每周一次，看见变化', 'weight', '⚖️', 12, '每周固定一天给宠物称重并记录，观察体态趋势。', 30),
    ('water-14', '每日换水 14 天', '干净的水，比零食重要', 'care', '💧', 14, '每天清洗水碗并更换饮用水，连续 14 天。', 40),
    ('groom-7', '梳毛 7 天', '少掉毛，多贴贴', 'care', '✨', 7, '每天梳毛 5 分钟，减少浮毛与打结。', 50),
    ('social-10', '带它出门 10 次', '见世面，也见朋友', 'walk', '🌿', 10, '每周带宠物去一次新的友好地点，完成 10 次。', 60)
ON DUPLICATE KEY UPDATE
    `title` = VALUES(`title`),
    `subtitle` = VALUES(`subtitle`),
    `category` = VALUES(`category`),
    `icon` = VALUES(`icon`),
    `target_days` = VALUES(`target_days`),
    `description` = VALUES(`description`),
    `sort` = VALUES(`sort`);

INSERT INTO `mkp_badge` (`code`, `name`, `icon`, `rule_type`, `threshold`, `description`, `sort`)
VALUES
    ('first-checkin', '初次打卡', '🌱', 'total', 1, '完成第一次打卡', 10),
    ('streak-7', '七日不坠', '🔥', 'streak', 7, '连续打卡 7 天', 20),
    ('streak-30', '月度自律', '🌙', 'streak', 30, '连续打卡 30 天', 30),
    ('streak-100', '百日之约', '👑', 'streak', 100, '连续打卡 100 天', 40),
    ('total-50', '打卡达人', '🎯', 'total', 50, '累计打卡 50 次', 50),
    ('total-100', '百次坚持', '💎', 'total', 100, '累计打卡 100 次', 60)
ON DUPLICATE KEY UPDATE
    `name` = VALUES(`name`),
    `icon` = VALUES(`icon`),
    `rule_type` = VALUES(`rule_type`),
    `threshold` = VALUES(`threshold`),
    `description` = VALUES(`description`),
    `sort` = VALUES(`sort`);

-- ------------------------------------------------------------
-- 4. 种子数据：宠物友好地点（演示数据）
-- ------------------------------------------------------------
INSERT INTO `mkp_place`
    (`name`, `category`, `city`, `district`, `address`, `lng`, `lat`, `pet_policy`,
     `allow_indoor`, `need_leash`, `has_pet_area`, `rating`, `source`)
VALUES
    ('珠江公园 · 草坪区', 'park', '广州', '天河', '金穗路 900 号', 113.330000, 23.118000, '可牵绳入园，草坪区可撒开，请自行清理粪便', 0, 1, 1, 4.8, 'official'),
    ('天河公园 · 东门步道', 'park', '广州', '天河', '中山大道西 218 号', 113.366000, 23.124000, '牵绳入园，禁止进入儿童游乐区', 0, 1, 0, 4.5, 'official'),
    ('华南植物园 · 外围绿道', 'park', '广州', '天河', '天源路 1190 号', 113.360000, 23.185000, '园区内不可带宠，外围绿道可以', 0, 1, 0, 4.3, 'ugc'),
    ('越秀公园 · 北门', 'park', '广州', '越秀', '解放北路 988 号', 113.264000, 23.137000, '早上 7 点前人少，建议牵短绳', 0, 1, 0, 4.2, 'ugc'),
    ('流花湖公园 · 西侧', 'park', '广州', '荔湾', '流花路 100 号', 113.256000, 23.135000, '牵绳可入，湖边长椅可短暂停留', 0, 1, 0, 4.4, 'official'),
    ('海珠湖公园 · 环湖道', 'park', '广州', '海珠', '新滘中路 168 号', 113.318000, 23.079000, '牵绳可入，周末人多建议早上', 0, 1, 0, 4.6, 'official'),
    ('二沙岛 · 江边绿道', 'park', '广州', '越秀', '晴波路', 113.322000, 23.122000, '开放式绿道，早晚遛狗高峰，注意避让骑行者', 0, 1, 0, 4.7, 'ugc'),
    ('白云山 · 云台花园外围', 'park', '广州', '白云', '广园中路 801 号', 113.296000, 23.179000, '园区不可入内，外围山道可牵绳通行', 0, 1, 0, 4.1, 'ugc'),
    ('花城广场 · 南段', 'park', '广州', '天河', '珠江东路', 113.324000, 23.119000, '晚上 9 点后人少，需牵绳并清理', 0, 1, 0, 4.0, 'ugc'),
    ('琶洲 · 会展公园', 'park', '广州', '海珠', '阅江中路 380 号', 113.370000, 23.100000, '牵绳可入，展会期间人流量大', 0, 1, 0, 4.2, 'official'),
    ('爪印咖啡 · 天河店', 'restaurant', '广州', '天河', '体育东路 116 号', 113.325000, 23.133000, '可带宠入内，提供宠物饮水碗，需牵绳或推车', 1, 1, 1, 4.9, 'official'),
    ('毛孩食堂 · 珠江新城', 'restaurant', '广州', '天河', '华夏路 30 号', 113.323000, 23.120000, '户外座位可带宠，室内需推车', 0, 1, 1, 4.6, 'ugc'),
    ('尾巴书房 · 东山口', 'restaurant', '广州', '越秀', '庙前直街 18 号', 113.290000, 23.125000, '安静小店，可带小型犬，需抱持或推车', 1, 1, 0, 4.7, 'ugc'),
    ('沙面 · 猫与咖啡', 'restaurant', '广州', '荔湾', '沙面北街 43 号', 113.243000, 23.108000, '店内有猫，带狗请先询问店员', 1, 1, 0, 4.3, 'ugc'),
    ('广粤天地 · 户外餐区', 'restaurant', '广州', '天河', '海清路 5 号', 113.344000, 23.118000, '户外餐区可带宠，需牵绳并避开用餐高峰', 0, 1, 0, 4.4, 'official'),
    ('猎德 · 江边小酒馆', 'restaurant', '广州', '天河', '猎德大道 20 号', 113.333000, 23.116000, '露台可带宠，需提前电话确认', 0, 1, 0, 4.1, 'ugc'),
    ('江南西 · 慢半拍咖啡', 'restaurant', '广州', '海珠', '江南西路 66 号', 113.287000, 23.096000, '可带宠入内，提供水碗', 1, 1, 0, 4.5, 'ugc'),
    ('北京路 · 老城茶室', 'restaurant', '广州', '越秀', '北京路 238 号', 113.268000, 23.125000, '仅户外座位可带宠', 0, 1, 0, 3.9, 'ugc'),
    ('白云山 · 宠物友好民宿', 'hotel', '广州', '白云', '同和路 88 号', 113.310000, 23.190000, '可携宠入住，需加收清洁费，中型犬需自带笼具', 1, 1, 1, 4.6, 'official'),
    ('从化 · 山野宠物营地', 'hotel', '广州', '从化', '温泉镇桃莲村', 113.640000, 23.620000, '整院包场，可撒开，需提前预约', 1, 0, 1, 4.9, 'official'),
    ('番禺 · 萌宠亲子酒店', 'hotel', '广州', '番禺', '市桥街光明北路 12 号', 113.360000, 22.950000, '可带 10kg 以下宠物入住，需签署协议', 1, 1, 0, 4.2, 'ugc'),
    ('南沙 · 海景宠物公寓', 'hotel', '广州', '南沙', '港前大道 5 号', 113.530000, 22.800000, '可带宠，电梯需抱持', 1, 1, 0, 4.0, 'ugc'),
    ('华南动物医院 · 天河', 'hospital', '广州', '天河', '五山路 483 号', 113.348000, 23.156000, '可带宠就诊，候诊区需牵绳或航空箱', 1, 1, 0, 4.8, 'official'),
    ('瑞鹏宠物医院 · 珠江新城', 'hospital', '广州', '天河', '华穗路 178 号', 113.320000, 23.125000, '24 小时急诊，需提前电话登记', 1, 1, 0, 4.5, 'official'),
    ('安安宠物医院 · 海珠', 'hospital', '广州', '海珠', '江南大道中 168 号', 113.280000, 23.090000, '可带宠，夜间急诊需加收', 1, 1, 0, 4.4, 'ugc'),
    ('正佳广场 · 宠物推车友好', 'mall', '广州', '天河', '天河路 228 号', 113.325000, 23.133000, '商场内需全程推车或抱持，中庭有宠物休息点', 1, 1, 1, 4.5, 'official'),
    ('天环广场 · 户外层', 'mall', '广州', '天河', '天河路 218 号', 113.323000, 23.135000, '仅户外层可带宠，需牵绳', 0, 1, 0, 4.2, 'ugc'),
    ('太古汇 · 指定出入口', 'mall', '广州', '天河', '天河路 383 号', 113.330000, 23.135000, '需推车，从 B1 指定电梯进入', 1, 1, 0, 4.0, 'ugc'),
    ('永庆坊 · 街区', 'mall', '广州', '荔湾', '恩宁路 99 号', 113.242000, 23.114000, '开放式街区可牵绳通行，店铺是否可入需询问', 0, 1, 0, 4.3, 'official'),
    ('莲花山公园 · 风筝广场', 'park', '深圳', '福田', '红荔路 6030 号', 114.057000, 22.556000, '牵绳可入，广场人多时建议避开', 0, 1, 0, 4.6, 'official'),
    ('深圳湾公园 · 海滨栈道', 'park', '深圳', '南山', '滨海大道', 113.940000, 22.510000, '牵绳可入，禁止进入红树林保护区', 0, 1, 0, 4.8, 'official'),
    ('华侨城 · 生态广场', 'park', '深圳', '南山', '侨城西街', 113.990000, 22.540000, '牵绳可入，周末有宠物市集', 0, 1, 1, 4.5, 'ugc'),
    ('海岸城 · 宠物友好餐厅', 'restaurant', '深圳', '南山', '文心五路 33 号', 113.934000, 22.517000, '户外座位可带宠', 0, 1, 0, 4.2, 'ugc'),
    ('千灯湖公园 · 环湖道', 'park', '佛山', '南海', '灯湖东路', 113.140000, 23.035000, '牵绳可入，晚上灯光较暗', 0, 1, 0, 4.4, 'official'),
    ('祖庙 · 岭南天地', 'mall', '佛山', '禅城', '祖庙路 21 号', 113.110000, 23.030000, '街区可牵绳通行，室内店铺需询问', 0, 1, 0, 4.3, 'ugc'),
    ('西樵山 · 山脚绿道', 'park', '佛山', '南海', '西樵镇', 113.010000, 22.940000, '山脚绿道可牵绳，山上景区不可', 0, 1, 0, 4.1, 'ugc')
ON DUPLICATE KEY UPDATE
    `category` = VALUES(`category`),
    `city` = VALUES(`city`),
    `district` = VALUES(`district`),
    `address` = VALUES(`address`),
    `lng` = VALUES(`lng`),
    `lat` = VALUES(`lat`),
    `pet_policy` = VALUES(`pet_policy`),
    `allow_indoor` = VALUES(`allow_indoor`),
    `need_leash` = VALUES(`need_leash`),
    `has_pet_area` = VALUES(`has_pet_area`),
    `rating` = VALUES(`rating`);

-- ------------------------------------------------------------
-- 5. 种子数据：打卡参与与记录（依赖 mkp_user 已有用户）
-- ------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS `tmp_day_seq`;
CREATE TEMPORARY TABLE `tmp_day_seq` (`n` INT PRIMARY KEY);
INSERT INTO `tmp_day_seq` (`n`) VALUES
    (1),(2),(3),(4),(5),(6),(7),(8),(9),(10),
    (11),(12),(13),(14),(15),(16),(17),(18),(19),(20),
    (21),(22),(23),(24),(25),(26),(27),(28),(29),(30);

INSERT IGNORE INTO `mkp_challenge_participant` (`challenge_id`, `user_id`)
SELECT c.`id`, u.`id`
FROM `mkp_challenge` c
JOIN (SELECT `id` FROM `mkp_user` ORDER BY `id` LIMIT 5) u
WHERE c.`id` IN (1, 2, 3);

INSERT IGNORE INTO `mkp_checkin_record` (`challenge_id`, `user_id`, `checkin_date`, `content`)
SELECT p.`challenge_id`,
       p.`user_id`,
       DATE_SUB(CURDATE(), INTERVAL s.`n` DAY),
       CONCAT('第 ', s.`n` + 1, ' 天：今天也认真记录了')
FROM `mkp_challenge_participant` p
JOIN `tmp_day_seq` s ON s.`n` <= 30
WHERE (p.`user_id` + s.`n`) % 3 = 0;

-- 每个参与挑战的人都补一条「昨天」的记录，保证演示时连续天数是有值的
INSERT IGNORE INTO `mkp_checkin_record` (`challenge_id`, `user_id`, `checkin_date`, `content`)
SELECT p.`challenge_id`, p.`user_id`, DATE_SUB(CURDATE(), INTERVAL 1 DAY), '昨天也打卡了'
FROM `mkp_challenge_participant` p;

UPDATE `mkp_challenge_participant` p
SET p.`total_count` = (
        SELECT COUNT(*) FROM `mkp_checkin_record` r
        WHERE r.`challenge_id` = p.`challenge_id` AND r.`user_id` = p.`user_id`
    ),
    p.`last_checkin_date` = (
        SELECT MAX(r.`checkin_date`) FROM `mkp_checkin_record` r
        WHERE r.`challenge_id` = p.`challenge_id` AND r.`user_id` = p.`user_id`
    );

UPDATE `mkp_challenge_participant` SET `streak` = LEAST(`total_count`, 7);
UPDATE `mkp_challenge_participant` SET `max_streak` = GREATEST(`streak`, LEAST(`total_count`, 12));

UPDATE `mkp_challenge` c
SET c.`participant_count` = (
    SELECT COUNT(*) FROM `mkp_challenge_participant` p WHERE p.`challenge_id` = c.`id`
);

DROP TEMPORARY TABLE IF EXISTS `tmp_day_seq`;
