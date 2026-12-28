-- ============================================================================
-- 电影票在线购票系统 - MySQL 8.0 建表脚本（schema.sql）
-- 数据库：movie_ticket
-- 引擎：InnoDB    字符集：utf8mb4    排序规则：utf8mb4_0900_ai_ci
-- 主键：BIGINT UNSIGNED 自增    金额：DECIMAL(10,2)    时间：DATETIME
-- 重要业务数据采用逻辑删除（deleted: 0-未删除, 1-已删除）
-- 执行顺序：schema.sql -> data.sql
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `movie_ticket`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE `movie_ticket`;
SET NAMES utf8mb4;
SET sql_mode = 'STRICT_TRANS_TABLES,NO_ENGINE_SUBSTITUTION';

-- 按依赖顺序反向删除，支持重复执行
DROP TABLE IF EXISTS `operation_log`;
DROP TABLE IF EXISTS `sys_message`;
DROP TABLE IF EXISTS `sys_config`;
DROP TABLE IF EXISTS `sys_role_permission`;
DROP TABLE IF EXISTS `sys_permission`;
DROP TABLE IF EXISTS `sys_user_role`;
DROP TABLE IF EXISTS `sys_user`;
DROP TABLE IF EXISTS `sys_role`;
DROP TABLE IF EXISTS `banner`;
DROP TABLE IF EXISTS `notice`;
DROP TABLE IF EXISTS `ticket`;
DROP TABLE IF EXISTS `refund_record`;
DROP TABLE IF EXISTS `payment_record`;
DROP TABLE IF EXISTS `order_item`;
DROP TABLE IF EXISTS `orders`;
DROP TABLE IF EXISTS `schedule_seat`;
DROP TABLE IF EXISTS `schedule`;
DROP TABLE IF EXISTS `seat`;
DROP TABLE IF EXISTS `hall`;
DROP TABLE IF EXISTS `cinema`;
DROP TABLE IF EXISTS `movie_review`;
DROP TABLE IF EXISTS `movie`;
DROP TABLE IF EXISTS `movie_category`;

-- ----------------------------------------------------------------------------
-- 1. 用户表
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_user` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户ID，主键',
    `username`    VARCHAR(50)     NOT NULL COMMENT '登录用户名',
    `password`    VARCHAR(100)    NOT NULL COMMENT '登录密码，BCrypt 加密存储',
    `phone`       VARCHAR(20)     NOT NULL COMMENT '手机号',
    `email`       VARCHAR(100)    DEFAULT NULL COMMENT '电子邮箱',
    `nickname`    VARCHAR(50)     DEFAULT NULL COMMENT '用户昵称',
    `avatar`      VARCHAR(255)    DEFAULT NULL COMMENT '头像图片 URL',
    `gender`      TINYINT         NOT NULL DEFAULT 0 COMMENT '性别：0-未知，1-男，2-女',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '账号状态：0-禁用，1-正常',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_phone` (`phone`),
    KEY `idx_status` (`status`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';

-- ----------------------------------------------------------------------------
-- 2. 角色表
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_role` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色ID，主键',
    `code`        VARCHAR(50)     NOT NULL COMMENT '角色编码：ADMIN-管理员，USER-普通用户',
    `name`        VARCHAR(50)     NOT NULL COMMENT '角色名称',
    `description` VARCHAR(200)    DEFAULT NULL COMMENT '角色描述',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '角色状态：0-禁用，1-启用',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';

-- ----------------------------------------------------------------------------
-- 3. 用户角色关联表
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_user_role` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '关联ID，主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '用户ID，关联 sys_user.id',
    `role_id`     BIGINT UNSIGNED NOT NULL COMMENT '角色ID，关联 sys_role.id',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_role` (`user_id`, `role_id`),
    KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关联表';

-- ----------------------------------------------------------------------------
-- 4. 权限表（管理端菜单/按钮/接口权限）
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_permission` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '权限ID，主键',
    `parent_id`   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '父级权限ID，0 表示顶级菜单',
    `code`        VARCHAR(100)    NOT NULL COMMENT '权限标识，如 movie:list、order:refund:audit',
    `name`        VARCHAR(50)     NOT NULL COMMENT '权限名称',
    `type`        TINYINT         NOT NULL DEFAULT 1 COMMENT '权限类型：1-菜单，2-按钮，3-接口',
    `path`        VARCHAR(200)    DEFAULT NULL COMMENT '前端路由路径或接口路径',
    `sort`        INT             NOT NULL DEFAULT 0 COMMENT '显示排序，数值越小越靠前',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '权限状态：0-禁用，1-启用',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_parent_id` (`parent_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限表';

-- ----------------------------------------------------------------------------
-- 5. 角色权限关联表
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_role_permission` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '关联ID，主键',
    `role_id`       BIGINT UNSIGNED NOT NULL COMMENT '角色ID，关联 sys_role.id',
    `permission_id` BIGINT UNSIGNED NOT NULL COMMENT '权限ID，关联 sys_permission.id',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
    KEY `idx_permission_id` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色权限关联表';

-- ----------------------------------------------------------------------------
-- 6. 电影分类表
-- ----------------------------------------------------------------------------
CREATE TABLE `movie_category` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '分类ID，主键',
    `name`        VARCHAR(50)     NOT NULL COMMENT '分类名称，如动作、喜剧、科幻',
    `sort`        INT             NOT NULL DEFAULT 0 COMMENT '显示排序，数值越小越靠前',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '分类状态：0-禁用，1-启用',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_name` (`name`),
    KEY `idx_status_sort` (`status`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='电影分类表';

-- ----------------------------------------------------------------------------
-- 7. 电影表
-- ----------------------------------------------------------------------------
CREATE TABLE `movie` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '电影ID，主键',
    `name`         VARCHAR(100)    NOT NULL COMMENT '电影名称',
    `original_name` VARCHAR(100)   DEFAULT NULL COMMENT '原名/外文名',
    `category_id`  BIGINT UNSIGNED NOT NULL COMMENT '电影分类ID，关联 movie_category.id',
    `director`     VARCHAR(100)    DEFAULT NULL COMMENT '导演',
    `actors`       VARCHAR(500)    DEFAULT NULL COMMENT '主演列表，多个以逗号分隔',
    `duration`     INT             NOT NULL DEFAULT 90 COMMENT '影片时长，单位：分钟',
    `language`     VARCHAR(50)     DEFAULT '普通话' COMMENT '对白语言',
    `region`       VARCHAR(50)     DEFAULT NULL COMMENT '制片地区',
    `release_date` DATE            DEFAULT NULL COMMENT '上映日期',
    `poster_url`   VARCHAR(255)    DEFAULT NULL COMMENT '海报图片 URL，由文件上传接口生成',
    `description`  TEXT            DEFAULT NULL COMMENT '剧情简介',
    `score`        DECIMAL(3,1)    NOT NULL DEFAULT 0.0 COMMENT '综合评分，范围 0.0-10.0',
    `status`       TINYINT         NOT NULL DEFAULT 0 COMMENT '上映状态：0-待上映，1-热映中，2-已下映',
    `hot`          TINYINT         NOT NULL DEFAULT 0 COMMENT '是否热门：0-否，1-是',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_name` (`name`),
    KEY `idx_category_id` (`category_id`),
    KEY `idx_status` (`status`),
    KEY `idx_release_date` (`release_date`),
    KEY `idx_score` (`score`),
    KEY `idx_hot_status` (`hot`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='电影表';

-- ----------------------------------------------------------------------------
-- 8. 电影评价表
-- ----------------------------------------------------------------------------
CREATE TABLE `movie_review` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '评价ID，主键',
    `movie_id`      BIGINT UNSIGNED NOT NULL COMMENT '电影ID，关联 movie.id',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '用户ID，关联 sys_user.id',
    `order_id`      BIGINT UNSIGNED DEFAULT NULL COMMENT '关联订单ID，用于校验观影后评价',
    `rating`        TINYINT         NOT NULL COMMENT '评分：1-1星，2-2星，3-3星，4-4星，5-5星',
    `content`       VARCHAR(1000)   DEFAULT NULL COMMENT '评价内容',
    `status`        TINYINT         NOT NULL DEFAULT 1 COMMENT '评价状态：0-隐藏，1-正常显示',
    `audit_user_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '审核管理员ID，关联 sys_user.id',
    `audit_time`    DATETIME        DEFAULT NULL COMMENT '审核时间',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_movie_id` (`movie_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_movie_status` (`movie_id`, `status`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='电影评价表';

-- ----------------------------------------------------------------------------
-- 9. 影院表
-- ----------------------------------------------------------------------------
CREATE TABLE `cinema` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '影院ID，主键',
    `name`        VARCHAR(100)    NOT NULL COMMENT '影院名称',
    `address`     VARCHAR(255)    NOT NULL COMMENT '影院详细地址',
    `phone`       VARCHAR(30)     DEFAULT NULL COMMENT '影院联系电话',
    `longitude`   DECIMAL(10,6)   DEFAULT NULL COMMENT '经度',
    `latitude`    DECIMAL(10,6)   DEFAULT NULL COMMENT '纬度',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '影院状态：0-停业，1-营业',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_name` (`name`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='影院表';

-- ----------------------------------------------------------------------------
-- 10. 影厅表
-- ----------------------------------------------------------------------------
CREATE TABLE `hall` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '影厅ID，主键',
    `cinema_id`    BIGINT UNSIGNED NOT NULL COMMENT '所属影院ID，关联 cinema.id',
    `name`         VARCHAR(50)     NOT NULL COMMENT '影厅名称，如 1号IMAX厅',
    `row_count`    INT             NOT NULL COMMENT '座位排数',
    `column_count` INT             NOT NULL COMMENT '每排座位数',
    `seat_type`    VARCHAR(50)     DEFAULT '普通厅' COMMENT '影厅类型：普通厅、IMAX厅、VIP厅、激光厅、亲子厅',
    `status`       TINYINT         NOT NULL DEFAULT 1 COMMENT '影厅状态：0-停用，1-启用',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_cinema_hall_name` (`cinema_id`, `name`),
    KEY `idx_cinema_id` (`cinema_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='影厅表';

-- ----------------------------------------------------------------------------
-- 11. 座位表
-- 说明：seat.status 表示座位物理/默认可售状态；每个场次的实际座位状态以 schedule_seat 为准
-- ----------------------------------------------------------------------------
CREATE TABLE `seat` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '座位ID，主键',
    `hall_id`     BIGINT UNSIGNED NOT NULL COMMENT '所属影厅ID，关联 hall.id',
    `row_no`      INT             NOT NULL COMMENT '排号，从 1 开始',
    `column_no`   INT             NOT NULL COMMENT '列号，从 1 开始',
    `seat_code`   VARCHAR(20)     NOT NULL COMMENT '座位编号，如 A01 表示第1排1座',
    `seat_type`   TINYINT         NOT NULL DEFAULT 0 COMMENT '座位类型：0-普通座，1-情侣座，2-VIP座',
    `status`      TINYINT         NOT NULL DEFAULT 0 COMMENT '座位状态：0-可选，1-已锁定，2-已售出，3-已退票，4-维修或不可售',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_hall_row_column` (`hall_id`, `row_no`, `column_no`),
    KEY `idx_hall_id` (`hall_id`),
    KEY `idx_seat_code` (`seat_code`),
    KEY `idx_hall_status` (`hall_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='座位表';

-- ----------------------------------------------------------------------------
-- 12. 场次表
-- 约束：同一影厅的 start_time 与 end_time 区间不允许重叠（由后端校验 + 索引保障查询效率）
-- ----------------------------------------------------------------------------
CREATE TABLE `schedule` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '场次ID，主键',
    `movie_id`    BIGINT UNSIGNED NOT NULL COMMENT '电影ID，关联 movie.id',
    `cinema_id`   BIGINT UNSIGNED NOT NULL COMMENT '影院ID，关联 cinema.id',
    `hall_id`     BIGINT UNSIGNED NOT NULL COMMENT '影厅ID，关联 hall.id',
    `start_time`  DATETIME        NOT NULL COMMENT '开场时间',
    `end_time`    DATETIME        NOT NULL COMMENT '结束时间，含片尾与散场时间',
    `price`       DECIMAL(10,2)   NOT NULL COMMENT '场次票价，单位：元',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '场次状态：1-售票中，2-已开场（停止售票），3-已结束，4-已取消',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_movie_start` (`movie_id`, `start_time`),
    KEY `idx_cinema_start` (`cinema_id`, `start_time`),
    KEY `idx_hall_start` (`hall_id`, `start_time`),
    KEY `idx_start_status` (`start_time`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='排片场次表';

-- ----------------------------------------------------------------------------
-- 13. 场次座位状态表（按场次隔离座位，支撑锁座/防超卖/乐观锁）
-- ----------------------------------------------------------------------------
CREATE TABLE `schedule_seat` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '场次座位ID，主键',
    `schedule_id`      BIGINT UNSIGNED NOT NULL COMMENT '场次ID，关联 schedule.id',
    `hall_id`          BIGINT UNSIGNED NOT NULL COMMENT '影厅ID，关联 hall.id',
    `seat_id`          BIGINT UNSIGNED NOT NULL COMMENT '座位ID，关联 seat.id',
    `seat_code`        VARCHAR(20)     NOT NULL COMMENT '座位编号冗余字段，便于展示',
    `status`           TINYINT         NOT NULL DEFAULT 0 COMMENT '座位状态：0-可选，1-已锁定，2-已售出，3-已退票，4-维修或不可售',
    `lock_user_id`     BIGINT UNSIGNED DEFAULT NULL COMMENT '锁座用户ID，关联 sys_user.id',
    `lock_expire_time` DATETIME        DEFAULT NULL COMMENT '锁座过期时间，超时后释放座位',
    `order_id`         BIGINT UNSIGNED DEFAULT NULL COMMENT '占用该座位的订单ID，关联 orders.id',
    `version`          INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，每次状态变更自增',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`          TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_schedule_seat` (`schedule_id`, `seat_id`),
    KEY `idx_hall_id` (`hall_id`),
    KEY `idx_lock_expire` (`status`, `lock_expire_time`),
    KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='场次座位状态表';

-- ----------------------------------------------------------------------------
-- 14. 订单主表
-- ----------------------------------------------------------------------------
CREATE TABLE `orders` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '订单ID，主键',
    `order_no`     VARCHAR(32)     NOT NULL COMMENT '订单业务编号，唯一，如 MT20261223000001',
    `user_id`      BIGINT UNSIGNED NOT NULL COMMENT '下单用户ID，关联 sys_user.id',
    `schedule_id`  BIGINT UNSIGNED NOT NULL COMMENT '场次ID，关联 schedule.id',
    `total_amount` DECIMAL(10,2)   NOT NULL COMMENT '订单总金额，单位：元',
    `pay_amount`   DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '实付金额，单位：元',
    `refund_amount` DECIMAL(10,2)  NOT NULL DEFAULT 0.00 COMMENT '已退款金额，单位：元',
    `order_status` TINYINT         NOT NULL DEFAULT 1 COMMENT '订单状态：1-待支付，2-已支付，3-已取消，4-已退票，5-已完成',
    `pay_status`   TINYINT         NOT NULL DEFAULT 0 COMMENT '支付状态：0-未支付，1-已支付，2-已退款，3-部分退款',
    `pay_time`     DATETIME        DEFAULT NULL COMMENT '支付时间',
    `cancel_time`  DATETIME        DEFAULT NULL COMMENT '取消时间',
    `expire_time`  DATETIME        DEFAULT NULL COMMENT '支付截止时间，超时未支付自动取消并释放座位',
    `refund_time`  DATETIME        DEFAULT NULL COMMENT '退票完成时间',
    `remark`       VARCHAR(500)    DEFAULT NULL COMMENT '订单备注',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_order_status` (`order_status`),
    KEY `idx_expire_time` (`expire_time`),
    KEY `idx_schedule_id` (`schedule_id`),
    KEY `idx_user_status` (`user_id`, `order_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单主表';

-- ----------------------------------------------------------------------------
-- 15. 订单明细表
-- ----------------------------------------------------------------------------
CREATE TABLE `order_item` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '订单明细ID，主键',
    `order_id`     BIGINT UNSIGNED NOT NULL COMMENT '订单ID，关联 orders.id',
    `schedule_id`  BIGINT UNSIGNED NOT NULL COMMENT '场次ID，关联 schedule.id',
    `seat_id`      BIGINT UNSIGNED NOT NULL COMMENT '座位ID，关联 seat.id',
    `seat_code`    VARCHAR(20)     NOT NULL COMMENT '座位编号',
    `ticket_price` DECIMAL(10,2)   NOT NULL COMMENT '单张票价，单位：元',
    `status`       TINYINT         NOT NULL DEFAULT 1 COMMENT '明细状态：1-有效，2-已取消，3-已退票',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_seat` (`order_id`, `seat_id`),
    KEY `idx_order_id` (`order_id`),
    KEY `idx_seat_id` (`seat_id`),
    KEY `idx_schedule_seat` (`schedule_id`, `seat_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单明细表';

-- ----------------------------------------------------------------------------
-- 16. 支付记录表
-- ----------------------------------------------------------------------------
CREATE TABLE `payment_record` (
    `id`             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '支付记录ID，主键',
    `payment_no`     VARCHAR(32)     NOT NULL COMMENT '支付单号，唯一',
    `order_no`       VARCHAR(32)     NOT NULL COMMENT '订单业务编号，关联 orders.order_no',
    `user_id`        BIGINT UNSIGNED NOT NULL COMMENT '支付用户ID，关联 sys_user.id',
    `amount`         DECIMAL(10,2)   NOT NULL COMMENT '支付金额，单位：元',
    `pay_method`     VARCHAR(20)     NOT NULL DEFAULT 'MOCK' COMMENT '支付方式：MOCK-模拟支付',
    `pay_status`     TINYINT         NOT NULL DEFAULT 0 COMMENT '支付状态：0-待支付，1-支付成功，2-支付失败，3-已退款',
    `transaction_no` VARCHAR(64)     DEFAULT NULL COMMENT '交易流水号，模拟支付渠道返回',
    `pay_time`       DATETIME        DEFAULT NULL COMMENT '发起支付时间',
    `callback_time`  DATETIME        DEFAULT NULL COMMENT '支付回调时间',
    `create_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`        TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_payment_no` (`payment_no`),
    KEY `idx_order_no` (`order_no`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_transaction_no` (`transaction_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='支付记录表';

-- ----------------------------------------------------------------------------
-- 17. 退款记录表
-- ----------------------------------------------------------------------------
CREATE TABLE `refund_record` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '退款记录ID，主键',
    `refund_no`     VARCHAR(32)     NOT NULL COMMENT '退款单号，唯一',
    `order_no`      VARCHAR(32)     NOT NULL COMMENT '订单业务编号，关联 orders.order_no',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '申请用户ID，关联 sys_user.id',
    `amount`        DECIMAL(10,2)   NOT NULL COMMENT '退款金额，单位：元',
    `refund_reason` VARCHAR(500)    DEFAULT NULL COMMENT '退票原因',
    `refund_status` TINYINT         NOT NULL DEFAULT 0 COMMENT '退款状态：0-待审核，1-审核通过（已退款），2-审核拒绝，3-退款失败',
    `audit_user_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '审核管理员ID，关联 sys_user.id',
    `audit_time`    DATETIME        DEFAULT NULL COMMENT '审核时间',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_refund_no` (`refund_no`),
    KEY `idx_order_no` (`order_no`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_refund_status` (`refund_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='退款记录表';

-- ----------------------------------------------------------------------------
-- 18. 电子票表
-- ----------------------------------------------------------------------------
CREATE TABLE `ticket` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '电子票ID，主键',
    `ticket_no`     VARCHAR(32)     NOT NULL COMMENT '电子票编号，唯一',
    `order_id`      BIGINT UNSIGNED NOT NULL COMMENT '订单ID，关联 orders.id',
    `order_item_id` BIGINT UNSIGNED NOT NULL COMMENT '订单明细ID，关联 order_item.id',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '持票用户ID，关联 sys_user.id',
    `schedule_id`   BIGINT UNSIGNED NOT NULL COMMENT '场次ID，关联 schedule.id',
    `seat_id`       BIGINT UNSIGNED NOT NULL COMMENT '座位ID，关联 seat.id',
    `seat_code`     VARCHAR(20)     NOT NULL COMMENT '座位编号',
    `qr_code`       VARCHAR(255)    DEFAULT NULL COMMENT '验票二维码内容或图片 URL',
    `ticket_status` TINYINT         NOT NULL DEFAULT 0 COMMENT '电子票状态：0-待出票，1-有效，2-已检票，3-已退票，4-已过期',
    `check_time`    DATETIME        DEFAULT NULL COMMENT '检票时间',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ticket_no` (`ticket_no`),
    KEY `idx_order_id` (`order_id`),
    KEY `idx_order_item_id` (`order_item_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_schedule_id` (`schedule_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='电子票表';

-- ----------------------------------------------------------------------------
-- 19. 公告表
-- ----------------------------------------------------------------------------
CREATE TABLE `notice` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '公告ID，主键',
    `title`        VARCHAR(150)    NOT NULL COMMENT '公告标题',
    `content`      TEXT            NOT NULL COMMENT '公告正文',
    `notice_type`  TINYINT         NOT NULL DEFAULT 1 COMMENT '公告类型：1-系统公告，2-活动通知，3-观影须知',
    `status`       TINYINT         NOT NULL DEFAULT 1 COMMENT '公告状态：0-草稿，1-已发布，2-已下线',
    `publish_time` DATETIME        DEFAULT NULL COMMENT '发布时间',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_status_publish` (`status`, `publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告表';

-- ----------------------------------------------------------------------------
-- 20. 轮播图表
-- ----------------------------------------------------------------------------
CREATE TABLE `banner` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '轮播图ID，主键',
    `title`       VARCHAR(150)    NOT NULL COMMENT '轮播图标题',
    `image_url`   VARCHAR(255)    NOT NULL COMMENT '图片 URL',
    `link_url`    VARCHAR(255)    DEFAULT NULL COMMENT '点击跳转地址',
    `sort`        INT             NOT NULL DEFAULT 0 COMMENT '显示排序，数值越小越靠前',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '轮播图状态：0-禁用，1-启用',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_status_sort` (`status`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='轮播图表';

-- ----------------------------------------------------------------------------
-- 21. 操作日志表
-- ----------------------------------------------------------------------------
CREATE TABLE `operation_log` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '日志ID，主键',
    `user_id`         BIGINT UNSIGNED DEFAULT NULL COMMENT '操作人ID，关联 sys_user.id',
    `username`        VARCHAR(50)     DEFAULT NULL COMMENT '操作人用户名',
    `module`          VARCHAR(50)     DEFAULT NULL COMMENT '操作模块，如订单、支付、电影',
    `operation`       VARCHAR(100)    DEFAULT NULL COMMENT '操作描述',
    `method`          VARCHAR(200)    DEFAULT NULL COMMENT '请求方法全限定名',
    `request_url`     VARCHAR(255)    DEFAULT NULL COMMENT '请求 URL',
    `request_params`  TEXT            DEFAULT NULL COMMENT '请求参数 JSON',
    `response_result` TEXT            DEFAULT NULL COMMENT '响应结果摘要',
    `ip`              VARCHAR(64)     DEFAULT NULL COMMENT '客户端 IP',
    `status`          TINYINT         NOT NULL DEFAULT 1 COMMENT '执行状态：0-失败，1-成功',
    `error_msg`       VARCHAR(1000)   DEFAULT NULL COMMENT '异常信息',
    `cost_time`       INT             NOT NULL DEFAULT 0 COMMENT '接口耗时，单位：毫秒',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志表';

-- ----------------------------------------------------------------------------
-- 22. 用户消息通知表
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_message` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '消息ID，主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '接收用户ID，关联 sys_user.id',
    `title`       VARCHAR(150)    NOT NULL COMMENT '消息标题',
    `content`     VARCHAR(500)    NOT NULL COMMENT '消息内容',
    `msg_type`    TINYINT         NOT NULL DEFAULT 4 COMMENT '消息类型：1-订单通知，2-支付通知，3-退票通知，4-系统消息',
    `is_read`     TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已读：0-未读，1-已读',
    `biz_no`      VARCHAR(64)     DEFAULT NULL COMMENT '关联业务编号，如订单号',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_user_read` (`user_id`, `is_read`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户消息通知表';

-- ----------------------------------------------------------------------------
-- 23. 系统配置表（可配置退票规则、锁座时长、限购数量等）
-- ----------------------------------------------------------------------------
CREATE TABLE `sys_config` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '配置ID，主键',
    `config_key`   VARCHAR(64)     NOT NULL COMMENT '配置键，唯一',
    `config_value` VARCHAR(255)    NOT NULL COMMENT '配置值',
    `config_desc`  VARCHAR(255)    DEFAULT NULL COMMENT '配置说明',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统配置表';

-- ============================================================================
-- 建表完成，共 23 张表（含 18 张必需表 + 5 张扩展表）
-- 扩展表：sys_permission、sys_role_permission、schedule_seat、sys_message、sys_config
-- ============================================================================
