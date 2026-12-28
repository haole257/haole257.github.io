-- ============================================================================
-- 电影票在线购票系统 - MySQL 8.0 初始化测试数据（data.sql）
-- 依赖：先执行 schema.sql
-- 说明：日期类测试数据使用 CURRENT_DATE()/NOW() 动态生成，保证任意时间导入均有可购场次
-- 测试账号：
--   管理员：admin / Admin@123
--   普通用户：zhangsan / 123456（其余普通用户初始密码同为 123456）
-- 密码均为 BCrypt($2a$10$) 加密结果
-- 海报/轮播图 URL 为占位路径，实际项目中通过文件上传接口上传后替换
-- ============================================================================

USE `movie_ticket`;
SET NAMES utf8mb4;
SET sql_mode = 'STRICT_TRANS_TABLES,NO_ENGINE_SUBSTITUTION';

-- ----------------------------------------------------------------------------
-- 1. 角色
-- ----------------------------------------------------------------------------
INSERT INTO `sys_role` (`id`, `code`, `name`, `description`, `status`) VALUES
(1, 'ADMIN', '系统管理员', '拥有电影、影院、排片、订单、用户、统计等全部管理权限', 1),
(2, 'USER',  '普通用户',   '拥有浏览电影、在线选座购票、查看订单与电子票、评价等权限', 1);

-- ----------------------------------------------------------------------------
-- 2. 权限（1-22 管理端权限，23-26 用户端权限）
-- ----------------------------------------------------------------------------
INSERT INTO `sys_permission` (`id`, `parent_id`, `code`, `name`, `type`, `path`, `sort`, `status`) VALUES
(1,  0,  'movie:manage',        '电影管理',     1, '/admin/movies',     1, 1),
(2,  0,  'cinema:manage',       '影院管理',     1, '/admin/cinemas',    2, 1),
(3,  0,  'schedule:manage',     '排片管理',     1, '/admin/schedules',  3, 1),
(4,  0,  'order:manage',        '订单管理',     1, '/admin/orders',     4, 1),
(5,  0,  'user:manage',         '用户管理',     1, '/admin/users',      5, 1),
(6,  0,  'review:manage',       '评价管理',     1, '/admin/reviews',    6, 1),
(7,  0,  'content:manage',      '内容管理',     1, '/admin/content',    7, 1),
(8,  0,  'statistic:view',      '数据统计',     1, '/admin/statistics', 8, 1),
(9,  1,  'movie:list',          '电影列表查询', 2, NULL, 1, 1),
(10, 1,  'movie:add',           '新增电影',     2, NULL, 2, 1),
(11, 1,  'movie:edit',          '编辑电影',     2, NULL, 3, 1),
(12, 1,  'movie:delete',        '删除电影',     2, NULL, 4, 1),
(13, 2,  'cinema:edit',         '维护影院影厅', 2, NULL, 1, 1),
(14, 2,  'seat:generate',       '生成座位矩阵', 2, NULL, 2, 1),
(15, 3,  'schedule:add',        '新增排片',     2, NULL, 1, 1),
(16, 4,  'order:refund:audit',  '退票审核',     2, NULL, 1, 1),
(17, 4,  'order:list',          '订单查询',     2, NULL, 2, 1),
(18, 5,  'user:status',         '账号启停',     2, NULL, 1, 1),
(19, 6,  'review:audit',        '评价审核',     2, NULL, 1, 1),
(20, 7,  'banner:edit',         '轮播图维护',   2, NULL, 1, 1),
(21, 7,  'notice:edit',         '公告维护',     2, NULL, 2, 1),
(22, 8,  'statistic:export',    '统计导出',     2, NULL, 1, 1),
(23, 0,  'user:profile',        '个人中心',     1, '/profile',         1, 1),
(24, 0,  'order:create',        '在线购票',     2, NULL, 2, 1),
(25, 0,  'order:refund:apply',  '申请退票',     2, NULL, 3, 1),
(26, 0,  'review:submit',       '发表评价',     2, NULL, 4, 1);

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 1, `id` FROM `sys_permission` WHERE `id` <= 22;

INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 2, `id` FROM `sys_permission` WHERE `id` >= 23;

-- ----------------------------------------------------------------------------
-- 3. 用户（admin 密码 Admin@123；其余密码 123456）
-- ----------------------------------------------------------------------------
INSERT INTO `sys_user` (`id`, `username`, `password`, `phone`, `email`, `nickname`, `avatar`, `gender`, `status`) VALUES
(1, 'admin',    '$2a$10$sdkSEoRCqDD2/erNeySQluCg9vrIAX8LUm6IzQteK70g6mU9xB8Mm', '13800000001', 'admin@example.com',    '影院管理员', NULL, 1, 1),
(2, 'zhangsan', '$2a$10$TlPM/HRFXE0SlB6FBszipOTTl1neJWMQr./IPYWyDoIpm.w6tt94y', '13800000002', 'zhangsan@example.com', '张三',       NULL, 1, 1),
(3, 'lisi',     '$2a$10$TlPM/HRFXE0SlB6FBszipOTTl1neJWMQr./IPYWyDoIpm.w6tt94y', '13800000003', 'lisi@example.com',     '李四',       NULL, 2, 1),
(4, 'wangwu',   '$2a$10$TlPM/HRFXE0SlB6FBszipOTTl1neJWMQr./IPYWyDoIpm.w6tt94y', '13800000004', 'wangwu@example.com',   '王五',       NULL, 1, 1),
(5, 'zhaoliu',  '$2a$10$TlPM/HRFXE0SlB6FBszipOTTl1neJWMQr./IPYWyDoIpm.w6tt94y', '13800000005', 'zhaoliu@example.com',  '赵六',       NULL, 2, 1),
(6, 'sunqi',    '$2a$10$TlPM/HRFXE0SlB6FBszipOTTl1neJWMQr./IPYWyDoIpm.w6tt94y', '13800000006', 'sunqi@example.com',    '孙七',       NULL, 0, 0);

INSERT INTO `sys_user_role` (`user_id`, `role_id`) VALUES
(1, 1),
(2, 2),
(3, 2),
(4, 2),
(5, 2),
(6, 2);

-- ----------------------------------------------------------------------------
-- 4. 电影分类
-- ----------------------------------------------------------------------------
INSERT INTO `movie_category` (`id`, `name`, `sort`, `status`) VALUES
(1, '动作', 1, 1),
(2, '喜剧', 2, 1),
(3, '科幻', 3, 1),
(4, '爱情', 4, 1),
(5, '悬疑', 5, 1),
(6, '动画', 6, 1),
(7, '剧情', 7, 1);

-- ----------------------------------------------------------------------------
-- 5. 电影
-- ----------------------------------------------------------------------------
INSERT INTO `movie` (`id`, `name`, `original_name`, `category_id`, `director`, `actors`, `duration`, `language`, `region`, `release_date`, `poster_url`, `description`, `score`, `status`, `hot`) VALUES
(1,  '星际回响',   'Echoes of the Stars', 3, '顾言', '林霄、沈知意、江辰',     128, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 10 DAY), '/upload/poster/movie-01.jpg', '人类深空探测船在遥远星系接收到一段来自未来的信号，宇航员们必须在燃料耗尽前解开时间闭环的秘密。', 9.2, 1, 1),
(2,  '春日来信',   'Letter in Spring',    4, '许墨', '白露、温言、苏晴',       106, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 5 DAY),  '/upload/poster/movie-02.jpg', '一封寄出二十年的信重新抵达小镇，两位陌生人 在樱花季重逢，重新找回未曾说出口的勇气。', 8.6, 1, 1),
(3,  '暗夜追踪',   'Night Pursuit',       5, '秦川', '陆离、唐野、叶青',       118, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 3 DAY),  '/upload/poster/movie-03.jpg', '一场暴雨夜的失踪案牵出尘封旧案，刑警与记者在十二小时内与时间赛跑，逼近真相。', 8.9, 1, 1),
(4,  '长安小食记', 'Taste of Chang''an',  2, '宋词', '何欢、孟甜、老周',       102, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 8 DAY),  '/upload/poster/movie-04.jpg', '三位性格迥异的年轻人在长安夜市合伙开小吃摊，笑料百出中找回对生活的热爱。', 8.1, 1, 0),
(5,  '深海之光',   'Light of the Deep',   6, '叶舟', '配音：小鹿、阿泽、宁宁',  96, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 12 DAY), '/upload/poster/movie-05.jpg', '浅海小丑鱼为寻找失散的父亲，与一只怕黑的发光水母结伴穿越深海奇境。', 8.8, 1, 1),
(6,  '逆风骑行',   'Against the Wind',    1, '韩铮', '裴远、周朗、夏禾',       124, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 2 DAY),  '/upload/poster/movie-06.jpg', '一支濒临解散的自行车队重返环山赛道，在极限爬坡中完成自我救赎。', 8.4, 1, 0),
(7,  '午夜剧场',   'Midnight Theatre',    5, '沈潜', '江宁、傅白、安宁',       110, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY),  '/upload/poster/movie-07.jpg', '老剧院每夜零点准时上演同一出戏，新来的场务发现观众名单里竟有三十年前失踪的人。', 8.3, 1, 0),
(8,  '云端之上',   'Above the Clouds',    7, '温叙', '程溪、陆知遥、顾安',     115, '普通话', '中国', CURRENT_DATE(),                             '/upload/poster/movie-08.jpg', '海拔四千米的云上小镇，一封未寄出的明信片连接起两代人的遗憾与和解。', 9.0, 1, 1),
(9,  '远山有风',   'Wind Over the Hills', 7, '舒怀', '方木、林晚、陈叔',       121, '普通话', '中国', DATE_ADD(CURRENT_DATE(), INTERVAL 7 DAY),  '/upload/poster/movie-09.jpg', '返乡青年在山区小学支教一年，用画笔和风铃为孩子们打开看世界的窗。', 0.0, 0, 0),
(10, '旧城往事',   'Old Town Memories',   4, '梁度', '许安、叶蓁、何生',       108, '普通话', '中国', DATE_SUB(CURRENT_DATE(), INTERVAL 60 DAY), '/upload/poster/movie-10.jpg', '拆迁前的老街巷里，一家照相馆保存着半座城市的旧时光。', 7.6, 2, 0);

-- ----------------------------------------------------------------------------
-- 6. 影院
-- ----------------------------------------------------------------------------
INSERT INTO `cinema` (`id`, `name`, `address`, `phone`, `longitude`, `latitude`, `status`) VALUES
(1, '烧冻鸡翅国际影城（天河城店）',   '广州市天河区天河路 208 号 6 层',   '020-38880001', 113.324520, 23.134520, 1),
(2, '光影时代影城（珠江新城店）', '广州市天河区花城大道 88 号 4 层',  '020-38880002', 113.318900, 23.119800, 1),
(3, '蓝鲸电影中心（体育西路店）', '广州市天河区体育西路 101 号 5 层', '020-38880003', 113.321100, 23.131100, 1);

-- ----------------------------------------------------------------------------
-- 7. 影厅
-- ----------------------------------------------------------------------------
INSERT INTO `hall` (`id`, `cinema_id`, `name`, `row_count`, `column_count`, `seat_type`, `status`) VALUES
(1, 1, '1号普通厅',      8,  10, '普通厅',       1),
(2, 1, '2号IMAX厅',     10,  12, 'IMAX厅',       1),
(3, 1, '3号VIP厅',       5,   8, 'VIP厅',        1),
(4, 2, '1号激光厅',      8,  12, '激光厅',       1),
(5, 2, '2号杜比全景声厅', 9,  14, '杜比厅',       1),
(6, 3, '1号标准厅',      6,  10, '普通厅',       1),
(7, 3, '2号亲子厅',      6,   8, '亲子厅',       1);

-- ----------------------------------------------------------------------------
-- 8. 批量生成座位矩阵与场次座位（需 CREATE ROUTINE 权限）
-- ----------------------------------------------------------------------------
DELIMITER $$

DROP PROCEDURE IF EXISTS `sp_init_hall_seats`$$
CREATE PROCEDURE `sp_init_hall_seats`(IN p_hall_id BIGINT UNSIGNED)
BEGIN
    DECLARE v_row INT DEFAULT 1;
    DECLARE v_col INT;
    DECLARE v_row_count INT;
    DECLARE v_col_count INT;
    DECLARE v_seat_type TINYINT DEFAULT 0;

    SELECT row_count, column_count INTO v_row_count, v_col_count
      FROM `hall` WHERE id = p_hall_id AND deleted = 0;

    IF v_row_count IS NOT NULL THEN
        WHILE v_row <= v_row_count DO
            SET v_col = 1;
            WHILE v_col <= v_col_count DO
                -- VIP 厅前两排为 VIP 座，其余为普通座
                SET v_seat_type = CASE WHEN p_hall_id = 3 AND v_row <= 2 THEN 2 ELSE 0 END;
                INSERT INTO `seat` (`hall_id`, `row_no`, `column_no`, `seat_code`, `seat_type`, `status`)
                VALUES (
                    p_hall_id,
                    v_row,
                    v_col,
                    CONCAT(CONVERT(CHAR(64 + v_row) USING utf8mb4), LPAD(v_col, 2, '0')),
                    v_seat_type,
                    0
                );
                SET v_col = v_col + 1;
            END WHILE;
            SET v_row = v_row + 1;
        END WHILE;
    END IF;
END$$

DROP PROCEDURE IF EXISTS `sp_init_schedule_seats`$$
CREATE PROCEDURE `sp_init_schedule_seats`(IN p_schedule_id BIGINT UNSIGNED)
BEGIN
    DECLARE v_hall_id BIGINT UNSIGNED;
    SELECT hall_id INTO v_hall_id FROM `schedule` WHERE id = p_schedule_id AND deleted = 0;
    IF v_hall_id IS NOT NULL THEN
        INSERT INTO `schedule_seat` (`schedule_id`, `hall_id`, `seat_id`, `seat_code`, `status`)
        SELECT p_schedule_id, s.hall_id, s.id, s.seat_code, s.status
          FROM `seat` s
         WHERE s.hall_id = v_hall_id AND s.deleted = 0
         ORDER BY s.row_no, s.column_no;
    END IF;
END$$

DELIMITER ;

CALL sp_init_hall_seats(1);
CALL sp_init_hall_seats(2);
CALL sp_init_hall_seats(3);
CALL sp_init_hall_seats(4);
CALL sp_init_hall_seats(5);
CALL sp_init_hall_seats(6);
CALL sp_init_hall_seats(7);

-- 模拟 2 个维修不可售座位
UPDATE `seat` SET `status` = 4
WHERE `hall_id` = 1 AND `seat_code` IN ('A01', 'A02');

-- ----------------------------------------------------------------------------
-- 9. 排片场次（end_time 按影片时长 + 15 分钟散场自动计算）
-- ----------------------------------------------------------------------------
INSERT INTO `schedule` (`id`, `movie_id`, `cinema_id`, `hall_id`, `start_time`, `end_time`, `price`, `status`) VALUES
(1,  1, 1, 1, TIMESTAMP(CURRENT_DATE(), '10:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 1) + 15, TIMESTAMP(CURRENT_DATE(), '10:00:00')), 45.00, 1),
(2,  2, 1, 2, TIMESTAMP(CURRENT_DATE(), '10:30:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 2) + 15, TIMESTAMP(CURRENT_DATE(), '10:30:00')), 55.00, 1),
(3,  3, 1, 3, TIMESTAMP(CURRENT_DATE(), '13:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 3) + 15, TIMESTAMP(CURRENT_DATE(), '13:00:00')), 65.00, 1),
(4,  1, 2, 4, TIMESTAMP(CURRENT_DATE(), '14:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 1) + 15, TIMESTAMP(CURRENT_DATE(), '14:00:00')), 45.00, 1),
(5,  4, 2, 5, TIMESTAMP(CURRENT_DATE(), '15:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 4) + 15, TIMESTAMP(CURRENT_DATE(), '15:00:00')), 50.00, 1),
(6,  5, 3, 6, TIMESTAMP(CURRENT_DATE(), '16:30:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 5) + 15, TIMESTAMP(CURRENT_DATE(), '16:30:00')), 40.00, 1),
(7,  6, 1, 1, TIMESTAMP(CURRENT_DATE(), '19:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 6) + 15, TIMESTAMP(CURRENT_DATE(), '19:00:00')), 48.00, 1),
(8,  2, 1, 2, TIMESTAMP(CURRENT_DATE(), '19:30:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 2) + 15, TIMESTAMP(CURRENT_DATE(), '19:30:00')), 55.00, 1),
(9,  7, 2, 5, TIMESTAMP(CURRENT_DATE(), '20:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 7) + 15, TIMESTAMP(CURRENT_DATE(), '20:00:00')), 50.00, 1),
(10, 8, 1, 1, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '10:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 8) + 15, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '10:00:00')), 45.00, 1),
(11, 1, 1, 2, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '13:30:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 1) + 15, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '13:30:00')), 60.00, 1),
(12, 4, 2, 5, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '16:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 4) + 15, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '16:00:00')), 50.00, 1),
(13, 3, 2, 4, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '15:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 3) + 15, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '15:00:00')), 50.00, 4),
(14, 6, 3, 7, TIMESTAMP(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '18:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 6) + 15, TIMESTAMP(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '18:00:00')), 42.00, 3),
(15, 8, 3, 6, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '19:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 8) + 15, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '19:00:00')), 45.00, 1),
(16, 5, 1, 2, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '20:00:00'), TIMESTAMPADD(MINUTE, (SELECT duration FROM movie WHERE id = 5) + 15, TIMESTAMP(DATE_ADD(CURRENT_DATE(), INTERVAL 1 DAY), '20:00:00')), 55.00, 1);

-- 按当前时间自动修正场次状态：1-售票中 / 2-已开场 / 3-已结束（13 号保持已取消）
UPDATE `schedule` s
JOIN `movie` m ON m.id = s.movie_id
SET s.status = CASE
        WHEN s.start_time > NOW() THEN 1
        WHEN TIMESTAMPADD(MINUTE, m.duration + 15, s.start_time) < NOW() THEN 3
        ELSE 2
    END
WHERE s.id <> 13;

CALL sp_init_schedule_seats(1);
CALL sp_init_schedule_seats(2);
CALL sp_init_schedule_seats(3);
CALL sp_init_schedule_seats(4);
CALL sp_init_schedule_seats(5);
CALL sp_init_schedule_seats(6);
CALL sp_init_schedule_seats(7);
CALL sp_init_schedule_seats(8);
CALL sp_init_schedule_seats(9);
CALL sp_init_schedule_seats(10);
CALL sp_init_schedule_seats(11);
CALL sp_init_schedule_seats(12);
CALL sp_init_schedule_seats(13);
CALL sp_init_schedule_seats(14);
CALL sp_init_schedule_seats(15);
CALL sp_init_schedule_seats(16);

-- ----------------------------------------------------------------------------
-- 10. 订单主表（覆盖待支付/已支付/已取消/已退票/已完成五种状态）
-- ----------------------------------------------------------------------------
INSERT INTO `orders` (`id`, `order_no`, `user_id`, `schedule_id`, `total_amount`, `pay_amount`, `refund_amount`, `order_status`, `pay_status`, `pay_time`, `cancel_time`, `expire_time`, `refund_time`, `remark`) VALUES
(1, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0001'), 2, 10, 90.00,  0.00,  0.00, 1, 0, NULL, NULL, DATE_ADD(NOW(), INTERVAL 10 MINUTE), NULL, '待支付订单，座位已临时锁定'),
(2, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0002'), 2, 11, 120.00, 120.00, 0.00, 2, 1, DATE_SUB(NOW(), INTERVAL 2 HOUR), NULL, NULL, NULL, 'IMAX 场次'),
(3, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0003'), 3, 15, 45.00,  0.00,  0.00, 3, 0, NULL, DATE_SUB(NOW(), INTERVAL 1 HOUR), NULL, NULL, '用户主动取消'),
(4, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0004'), 3, 12, 50.00,  50.00, 50.00, 4, 2, DATE_SUB(NOW(), INTERVAL 3 HOUR), NULL, NULL, NOW(), '行程变更申请退票'),
(5, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0005'), 4, 10, 90.00,  90.00, 0.00, 2, 1, DATE_SUB(NOW(), INTERVAL 4 HOUR), NULL, NULL, NULL, NULL),
(6, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0006'), 5, 16, 165.00, 165.00, 0.00, 2, 1, DATE_SUB(NOW(), INTERVAL 5 HOUR), NULL, NULL, NULL, '三人同行'),
(7, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0007'), 4, 14, 84.00,  84.00, 0.00, 5, 1, TIMESTAMP(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '17:00:00'), NULL, NULL, NULL, '历史已完成订单');

-- ----------------------------------------------------------------------------
-- 11. 订单明细表
-- ----------------------------------------------------------------------------
INSERT INTO `order_item` (`id`, `order_id`, `schedule_id`, `seat_id`, `seat_code`, `ticket_price`, `status`) VALUES
(1,  1, 10, (SELECT id FROM seat WHERE hall_id = 1 AND seat_code = 'C05'), 'C05', 45.00, 1),
(2,  1, 10, (SELECT id FROM seat WHERE hall_id = 1 AND seat_code = 'C06'), 'C06', 45.00, 1),
(3,  2, 11, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'D08'), 'D08', 60.00, 1),
(4,  2, 11, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'D09'), 'D09', 60.00, 1),
(5,  3, 15, (SELECT id FROM seat WHERE hall_id = 6 AND seat_code = 'B04'), 'B04', 45.00, 2),
(6,  4, 12, (SELECT id FROM seat WHERE hall_id = 5 AND seat_code = 'F10'), 'F10', 50.00, 3),
(7,  5, 10, (SELECT id FROM seat WHERE hall_id = 1 AND seat_code = 'A05'), 'A05', 45.00, 1),
(8,  5, 10, (SELECT id FROM seat WHERE hall_id = 1 AND seat_code = 'A06'), 'A06', 45.00, 1),
(9,  6, 16, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'E05'), 'E05', 55.00, 1),
(10, 6, 16, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'E06'), 'E06', 55.00, 1),
(11, 6, 16, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'E07'), 'E07', 55.00, 1),
(12, 7, 14, (SELECT id FROM seat WHERE hall_id = 7 AND seat_code = 'C03'), 'C03', 42.00, 1),
(13, 7, 14, (SELECT id FROM seat WHERE hall_id = 7 AND seat_code = 'C04'), 'C04', 42.00, 1);

-- ----------------------------------------------------------------------------
-- 12. 同步场次座位状态（锁座 / 已售 / 已退票 / 超时锁）
-- ----------------------------------------------------------------------------
-- 订单 1：待支付，锁定 2 个座位
UPDATE `schedule_seat`
   SET status = 1, lock_user_id = 2, lock_expire_time = DATE_ADD(NOW(), INTERVAL 10 MINUTE), order_id = 1
 WHERE schedule_id = 10 AND seat_code IN ('C05', 'C06');

-- 订单 2、5、6、7：已支付/已完成，座位已售出
UPDATE `schedule_seat` SET status = 2, lock_user_id = 2, order_id = 2
 WHERE schedule_id = 11 AND seat_code IN ('D08', 'D09');
UPDATE `schedule_seat` SET status = 2, lock_user_id = 4, order_id = 5
 WHERE schedule_id = 10 AND seat_code IN ('A05', 'A06');
UPDATE `schedule_seat` SET status = 2, lock_user_id = 5, order_id = 6
 WHERE schedule_id = 16 AND seat_code IN ('E05', 'E06', 'E07');
UPDATE `schedule_seat` SET status = 2, lock_user_id = 4, order_id = 7
 WHERE schedule_id = 14 AND seat_code IN ('C03', 'C04');

-- 订单 4：已退票，座位状态回退为 3-已退票
UPDATE `schedule_seat` SET status = 3, lock_user_id = NULL, lock_expire_time = NULL, order_id = 4
 WHERE schedule_id = 12 AND seat_code = 'F10';

-- 模拟一笔已超时的锁座，供定时任务释放验证
UPDATE `schedule_seat` SET status = 1, lock_user_id = 5, lock_expire_time = DATE_SUB(NOW(), INTERVAL 2 MINUTE)
 WHERE schedule_id = 10 AND seat_code IN ('B05', 'B06');

-- ----------------------------------------------------------------------------
-- 13. 支付记录（包含一次支付失败记录，用于验证幂等与异常日志）
-- ----------------------------------------------------------------------------
INSERT INTO `payment_record` (`id`, `payment_no`, `order_no`, `user_id`, `amount`, `pay_method`, `pay_status`, `transaction_no`, `pay_time`, `callback_time`) VALUES
(1, CONCAT('PAY', DATE_FORMAT(NOW(), '%Y%m%d'), '0001'), CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0001'), 2, 90.00,  'MOCK', 2, NULL,                            DATE_SUB(NOW(), INTERVAL 5 MINUTE),  DATE_SUB(NOW(), INTERVAL 5 MINUTE)),
(2, CONCAT('PAY', DATE_FORMAT(NOW(), '%Y%m%d'), '0002'), CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0002'), 2, 120.00, 'MOCK', 1, 'MOCKTX202600000002',                DATE_SUB(NOW(), INTERVAL 2 HOUR),    DATE_SUB(NOW(), INTERVAL 2 HOUR)),
(3, CONCAT('PAY', DATE_FORMAT(NOW(), '%Y%m%d'), '0003'), CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0004'), 3, 50.00,  'MOCK', 3, 'MOCKTX202600000003',                DATE_SUB(NOW(), INTERVAL 3 HOUR),    DATE_SUB(NOW(), INTERVAL 3 HOUR)),
(4, CONCAT('PAY', DATE_FORMAT(NOW(), '%Y%m%d'), '0004'), CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0005'), 4, 90.00,  'MOCK', 1, 'MOCKTX202600000004',                DATE_SUB(NOW(), INTERVAL 4 HOUR),    DATE_SUB(NOW(), INTERVAL 4 HOUR)),
(5, CONCAT('PAY', DATE_FORMAT(NOW(), '%Y%m%d'), '0005'), CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0006'), 5, 165.00, 'MOCK', 1, 'MOCKTX202600000005',                DATE_SUB(NOW(), INTERVAL 5 HOUR),    DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(6, CONCAT('PAY', DATE_FORMAT(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '%Y%m%d'), '0006'), CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0007'), 4, 84.00, 'MOCK', 1, 'MOCKTX202600000006', TIMESTAMP(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '17:00:00'), TIMESTAMP(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '17:00:01'));

-- ----------------------------------------------------------------------------
-- 14. 退款记录
-- ----------------------------------------------------------------------------
INSERT INTO `refund_record` (`id`, `refund_no`, `order_no`, `user_id`, `amount`, `refund_reason`, `refund_status`, `audit_user_id`, `audit_time`) VALUES
(1, CONCAT('RF', DATE_FORMAT(NOW(), '%Y%m%d'), '0001'), CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0004'), 3, 50.00, '开场前临时有事，申请退票', 1, 1, NOW());

-- ----------------------------------------------------------------------------
-- 15. 电子票（qr_code 存储验票令牌，前端使用 QRCode 组件生成二维码）
-- ----------------------------------------------------------------------------
INSERT INTO `ticket` (`id`, `ticket_no`, `order_id`, `order_item_id`, `user_id`, `schedule_id`, `seat_id`, `seat_code`, `qr_code`, `ticket_status`, `check_time`) VALUES
(1,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0001'), 2, 3,  2, 11, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'D08'), 'D08', 'MOVIETICKET|TICKET-0001|D08', 1, NULL),
(2,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0002'), 2, 4,  2, 11, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'D09'), 'D09', 'MOVIETICKET|TICKET-0002|D09', 1, NULL),
(3,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0003'), 4, 6,  3, 12, (SELECT id FROM seat WHERE hall_id = 5 AND seat_code = 'F10'), 'F10', 'MOVIETICKET|TICKET-0003|F10', 3, NULL),
(4,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0004'), 5, 7,  4, 10, (SELECT id FROM seat WHERE hall_id = 1 AND seat_code = 'A05'), 'A05', 'MOVIETICKET|TICKET-0004|A05', 1, NULL),
(5,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0005'), 5, 8,  4, 10, (SELECT id FROM seat WHERE hall_id = 1 AND seat_code = 'A06'), 'A06', 'MOVIETICKET|TICKET-0005|A06', 1, NULL),
(6,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0006'), 6, 9,  5, 16, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'E05'), 'E05', 'MOVIETICKET|TICKET-0006|E05', 1, NULL),
(7,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0007'), 6, 10, 5, 16, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'E06'), 'E06', 'MOVIETICKET|TICKET-0007|E06', 1, NULL),
(8,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0008'), 6, 11, 5, 16, (SELECT id FROM seat WHERE hall_id = 2 AND seat_code = 'E07'), 'E07', 'MOVIETICKET|TICKET-0008|E07', 1, NULL),
(9,  CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0009'), 7, 12, 4, 14, (SELECT id FROM seat WHERE hall_id = 7 AND seat_code = 'C03'), 'C03', 'MOVIETICKET|TICKET-0009|C03', 2, TIMESTAMP(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '17:45:00')),
(10, CONCAT('TK', DATE_FORMAT(NOW(), '%Y%m%d'), '0010'), 7, 13, 4, 14, (SELECT id FROM seat WHERE hall_id = 7 AND seat_code = 'C04'), 'C04', 'MOVIETICKET|TICKET-0010|C04', 2, TIMESTAMP(DATE_SUB(CURRENT_DATE(), INTERVAL 1 DAY), '17:45:00'));

-- ----------------------------------------------------------------------------
-- 16. 电影评价
-- ----------------------------------------------------------------------------
INSERT INTO `movie_review` (`id`, `movie_id`, `user_id`, `order_id`, `rating`, `content`, `status`, `audit_user_id`, `audit_time`, `create_time`) VALUES
(1, 8, 4, 7, 5, '画面和配乐都很治愈，云上小镇的取景美得不像话，结尾的和解让人释怀。', 1, NULL, NULL, DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(2, 6, 2, NULL, 4, '爬坡那段镜头调度很燃，节奏稍慢但特别适合大银幕观看。', 1, NULL, NULL, DATE_SUB(NOW(), INTERVAL 15 HOUR)),
(3, 1, 5, NULL, 5, '二刷 IMAX，时间闭环的伏笔全都对上了，强烈推荐！', 1, NULL, NULL, DATE_SUB(NOW(), INTERVAL 8 HOUR)),
(4, 2, 3, NULL, 3, '故事挺温柔的，但中段铺垫略显冗长。', 1, NULL, NULL, DATE_SUB(NOW(), INTERVAL 6 HOUR)),
(5, 3, 5, NULL, 1, '【违规广告】刷评引流请删', 0, 1, NOW(), DATE_SUB(NOW(), INTERVAL 3 HOUR));

-- ----------------------------------------------------------------------------
-- 17. 公告与轮播图
-- ----------------------------------------------------------------------------
INSERT INTO `notice` (`id`, `title`, `content`, `notice_type`, `status`, `publish_time`) VALUES
(1, '关于线上选座与退票规则的说明', '尊敬的用户：提交订单后座位将为您锁定 10 分钟，请在支付截止时间前完成支付；距开场 30 分钟以上可在线申请退票，开场前 10 分钟内不再受理退票。', 3, 1, DATE_SUB(NOW(), INTERVAL 7 DAY)),
(2, 'IMAX 厅新片上映通知', '《星际回响》《春日来信》IMAX 版本现已开放预售，欢迎前往烧冻鸡翅国际影城（天河城店）2号IMAX厅观影。', 2, 1, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, '系统维护公告（草稿）', '为提升购票体验，计划于下周三凌晨进行系统升级维护。', 1, 0, NULL);

INSERT INTO `banner` (`id`, `title`, `image_url`, `link_url`, `sort`, `status`) VALUES
(1, '星际回响 · 全网热映', '/upload/banner/banner-01.jpg', '/movie/1', 1, 1),
(2, '春日来信 · 浪漫献映', '/upload/banner/banner-02.jpg', '/movie/2', 2, 1),
(3, 'IMAX 沉浸观影季',     '/upload/banner/banner-03.jpg', '/cinema/1', 3, 1),
(4, '会员专享周三半价日',   '/upload/banner/banner-04.jpg', '/notice/1', 4, 0);

-- ----------------------------------------------------------------------------
-- 18. 操作日志与用户消息
-- ----------------------------------------------------------------------------
INSERT INTO `operation_log` (`id`, `user_id`, `username`, `module`, `operation`, `method`, `request_url`, `request_params`, `ip`, `status`, `error_msg`, `cost_time`, `create_time`) VALUES
(1, 1, 'admin',    '排片管理', '新增场次', 'com.movie.controller.ScheduleController#save', '/api/admin/schedules', '{"movieId":8,"hallId":1,"price":45.00}', '127.0.0.1', 1, NULL, 35, DATE_SUB(NOW(), INTERVAL 6 HOUR)),
(2, 2, 'zhangsan', '订单',     '创建订单', 'com.movie.controller.OrderController#create', '/api/orders', '{"scheduleId":10,"seatCodes":["C05","C06"]}', '127.0.0.1', 1, NULL, 82, DATE_SUB(NOW(), INTERVAL 10 MINUTE)),
(3, 2, 'zhangsan', '支付',     '模拟支付失败', 'com.movie.controller.PaymentController#mockPay', '/api/payments/mock', '{"orderNo":"MT0001"}', '127.0.0.1', 0, '模拟支付渠道返回失败', 140, DATE_SUB(NOW(), INTERVAL 5 MINUTE)),
(4, 1, 'admin',    '退票审核', '审核通过', 'com.movie.controller.RefundController#audit', '/api/admin/refunds/1/audit', '{"approve":true}', '127.0.0.1', 1, NULL, 48, NOW());

INSERT INTO `sys_message` (`id`, `user_id`, `title`, `content`, `msg_type`, `is_read`, `biz_no`) VALUES
(1, 2, '支付失败提醒', '您的订单支付未成功，请尽快在支付截止时间前重新支付，否则座位将自动释放。', 2, 0, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0001')),
(2, 2, '购票成功通知', '您已成功购买《星际回响》2 张电影票，请到影院取票或出示电子票二维码。', 2, 1, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0002')),
(3, 3, '退票完成通知', '您的退票申请已审核通过，退款 ¥50.00 已原路退回。', 3, 0, CONCAT('MT', DATE_FORMAT(NOW(), '%Y%m%d'), '0004')),
(4, 4, '系统公告',     '距开场 30 分钟以上可在线申请退票，请合理安排观影时间。', 4, 1, NULL);

-- ----------------------------------------------------------------------------
-- 19. 系统配置
-- ----------------------------------------------------------------------------
INSERT INTO `sys_config` (`config_key`, `config_value`, `config_desc`) VALUES
('seat.lock.minutes',            '10', '座位临时锁定时长（分钟），建议 5-10 分钟'),
('order.expire.minutes',         '10', '订单支付截止时间（分钟），超时自动取消并释放座位'),
('refund.before.start.minutes',  '30', '允许申请退票的最小提前时间（分钟），距开场不少于此值'),
('refund.banned.within.minutes', '10', '开场前此时间范围内禁止退票（分钟）'),
('order.max.tickets',            '6',  '单笔订单最大购票张数'),
('schedules.scan.minutes',       '5',  '场次状态定时扫描间隔（分钟）');

-- ----------------------------------------------------------------------------
-- 清理临时存储过程（若需重复导入座位，可保留这两个过程）
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS `sp_init_hall_seats`;
DROP PROCEDURE IF EXISTS `sp_init_schedule_seats`;

-- ============================================================================
-- 初始化数据完成
-- 统计：2 角色、26 权限、6 用户、7 分类、10 电影、3 影院、7 影厅、
--       570 座位、16 场次、7 订单、13 订单明细、6 支付记录、1 退款记录、
--       10 电子票、5 评价、3 公告、4 轮播图、4 操作日志、4 消息、6 系统配置
-- ============================================================================
