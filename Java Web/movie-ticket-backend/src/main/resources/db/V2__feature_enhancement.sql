-- ============================================================================
-- 电影票在线购票系统 - V2 功能增强增量脚本（V2__feature_enhancement.sql）
-- 基线：schema.sql（23 张表） + data.sql
-- 原则：只新增、只扩展，绝不 DROP TABLE / DROP COLUMN / 修改既有列含义
-- 规范：InnoDB / utf8mb4 / utf8mb4_0900_ai_ci / 金额 DECIMAL(10,2) / 时间 DATETIME
--       全字段中文注释 / 逻辑删除 / 逻辑外键（不建物理外键）/ 必要索引
-- 幂等：可重复执行（CREATE TABLE IF NOT EXISTS + information_schema 判定的动态 DDL
--       + INSERT ... ON DUPLICATE KEY UPDATE / INSERT IGNORE）
-- 执行：mysql < V2__feature_enhancement.sql
-- ============================================================================

USE `movie_ticket`;
SET NAMES utf8mb4;

-- ----------------------------------------------------------------------------
-- 0. 幂等辅助存储过程（MySQL 8 不支持 ADD COLUMN IF NOT EXISTS / ADD INDEX IF NOT EXISTS）
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS `sp_add_column_if_absent`;
DROP PROCEDURE IF EXISTS `sp_add_index_if_absent`;

DELIMITER $$
CREATE PROCEDURE `sp_add_column_if_absent`(
    IN p_table  VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_ddl    TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.`COLUMNS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME`   = p_table
          AND `COLUMN_NAME`  = p_column
    ) THEN
        SET @_v2_ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN ', p_ddl);
        PREPARE v2_stmt FROM @_v2_ddl;
        EXECUTE v2_stmt;
        DEALLOCATE PREPARE v2_stmt;
    END IF;
END$$

CREATE PROCEDURE `sp_add_index_if_absent`(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_ddl   TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.`STATISTICS`
        WHERE `TABLE_SCHEMA` = DATABASE()
          AND `TABLE_NAME`   = p_table
          AND `INDEX_NAME`   = p_index
    ) THEN
        SET @_v2_ddl = CONCAT('ALTER TABLE `', p_table, '` ADD ', p_ddl);
        PREPARE v2_stmt FROM @_v2_ddl;
        EXECUTE v2_stmt;
        DEALLOCATE PREPARE v2_stmt;
    END IF;
END$$
DELIMITER ;

-- ============================================================================
-- 一、新增表（10 张）
-- 说明：需求清单中的 message 复用 sys_message、operation_log 复用已有表，见第二节扩展
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. 用户电影收藏表
-- 幂等语义：uk_user_movie 保证一人一影一条；取消收藏置 deleted=1，重新收藏置回 0
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_favorite` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '收藏ID，主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '用户ID，逻辑外键关联 sys_user.id',
    `movie_id`    BIGINT UNSIGNED NOT NULL COMMENT '电影ID，逻辑外键关联 movie.id',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-已收藏，1-已取消收藏',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_movie` (`user_id`, `movie_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_movie_id` (`movie_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户电影收藏表';

-- ----------------------------------------------------------------------------
-- 2. 用户想看表
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_wish` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '想看ID，主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '用户ID，逻辑外键关联 sys_user.id',
    `movie_id`    BIGINT UNSIGNED NOT NULL COMMENT '电影ID，逻辑外键关联 movie.id',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '标记想看时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-想看，1-已取消想看',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_movie` (`user_id`, `movie_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_movie_id` (`movie_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户想看电影表';

-- ----------------------------------------------------------------------------
-- 3. 优惠券定义表
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `coupon` (
    `id`             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '优惠券ID，主键',
    `name`           VARCHAR(100)    NOT NULL COMMENT '优惠券名称',
    `coupon_type`    TINYINT         NOT NULL DEFAULT 1 COMMENT '券类型：1-满减券，2-折扣券，3-代金券，4-限时券',
    `face_value`     DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '券面值或满减金额或代金券抵扣金额，单位：元',
    `discount_rate`  DECIMAL(4,2)    DEFAULT NULL COMMENT '折扣率，8.50 表示 8.5 折，仅折扣券使用',
    `min_amount`     DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '使用门槛：订单原始金额达到该值方可使用，单位：元',
    `max_discount`   DECIMAL(10,2)   DEFAULT NULL COMMENT '折扣券最高优惠金额上限，单位：元',
    `scope_type`     TINYINT         NOT NULL DEFAULT 1 COMMENT '适用范围：1-全场通用，2-指定电影，3-指定影院，4-指定场次',
    `scope_ids`      VARCHAR(500)    DEFAULT NULL COMMENT '适用范围ID列表，逗号分隔，全场通用时为空',
    `total_count`    INT             NOT NULL DEFAULT 0 COMMENT '发放总量，0 表示不限量',
    `received_count` INT             NOT NULL DEFAULT 0 COMMENT '已领取数量，用条件更新防并发超发',
    `per_user_limit` INT             NOT NULL DEFAULT 1 COMMENT '每用户领取上限',
    `valid_type`     TINYINT         NOT NULL DEFAULT 1 COMMENT '有效期类型：1-固定起止时间，2-领取后 N 天内有效',
    `start_time`     DATETIME        DEFAULT NULL COMMENT '有效期开始时间或领取开放时间',
    `end_time`       DATETIME        DEFAULT NULL COMMENT '有效期结束时间或领取截止时间',
    `valid_days`     INT             DEFAULT NULL COMMENT '领取后有效天数，valid_type=2 时生效',
    `status`         TINYINT         NOT NULL DEFAULT 1 COMMENT '券状态：0-草稿，1-发放中，2-已停发，3-已结束',
    `description`    VARCHAR(500)    DEFAULT NULL COMMENT '使用说明',
    `create_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`        TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_type_status` (`coupon_type`, `status`),
    KEY `idx_status_time` (`status`, `start_time`, `end_time`),
    KEY `idx_end_time` (`end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='优惠券定义表';

-- ----------------------------------------------------------------------------
-- 4. 用户优惠券表（券包）
-- 状态流转：0-未使用 -> 1-已使用；取消/退票按规则退回时置回 0 并清空订单号与使用时间
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_coupon` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户券ID，主键',
    `user_id`      BIGINT UNSIGNED NOT NULL COMMENT '持有用户ID，逻辑外键关联 sys_user.id',
    `coupon_id`    BIGINT UNSIGNED NOT NULL COMMENT '优惠券ID，逻辑外键关联 coupon.id',
    `coupon_no`    VARCHAR(32)     NOT NULL COMMENT '用户券唯一编号，核销凭据',
    `status`       TINYINT         NOT NULL DEFAULT 0 COMMENT '券状态：0-未使用，1-已使用，2-已过期，3-已作废',
    `order_no`     VARCHAR(32)     DEFAULT NULL COMMENT '使用订单号，逻辑外键关联 orders.order_no',
    `receive_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '领取时间',
    `use_time`     DATETIME        DEFAULT NULL COMMENT '使用时间',
    `expire_time`  DATETIME        DEFAULT NULL COMMENT '过期时间，由券有效期规则计算',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_coupon_no` (`coupon_no`),
    KEY `idx_user_status` (`user_id`, `status`),
    KEY `idx_coupon_id` (`coupon_id`),
    KEY `idx_order_no` (`order_no`),
    KEY `idx_expire_time` (`expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户优惠券表';

-- ----------------------------------------------------------------------------
-- 5. 会员等级表
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `member_level` (
    `id`                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '会员等级ID，主键',
    `code`              VARCHAR(30)     NOT NULL COMMENT '等级编码：NORMAL/SILVER/GOLD/DIAMOND',
    `name`              VARCHAR(50)     NOT NULL COMMENT '等级名称',
    `level_value`       TINYINT         NOT NULL DEFAULT 1 COMMENT '等级数值，越大越高',
    `min_growth`        INT             NOT NULL DEFAULT 0 COMMENT '升级所需成长值下限',
    `min_amount`        DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '升级所需累计消费金额下限，单位：元',
    `min_orders`        INT             NOT NULL DEFAULT 0 COMMENT '升级所需累计订单数下限',
    `discount_rate`     DECIMAL(4,2)    NOT NULL DEFAULT 10.00 COMMENT '购票折扣，10.00 表示不打折，8.50 表示 8.5 折',
    `point_rate`        DECIMAL(6,2)    NOT NULL DEFAULT 1.00 COMMENT '积分获取倍率，每消费 1 元基础积分乘以该倍率',
    `refund_fee_waive`  TINYINT         NOT NULL DEFAULT 0 COMMENT '是否减免退票手续费：0-否，1-是',
    `priority_booking`  TINYINT         NOT NULL DEFAULT 0 COMMENT '是否享优先购票：0-否，1-是',
    `benefits`          VARCHAR(500)    DEFAULT NULL COMMENT '权益说明，多个以中文分号分隔',
    `icon_url`          VARCHAR(255)    DEFAULT NULL COMMENT '等级图标 URL',
    `sort`              INT             NOT NULL DEFAULT 0 COMMENT '显示排序，数值越小越靠前',
    `status`            TINYINT         NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
    `create_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_level_value` (`level_value`),
    KEY `idx_status_sort` (`status`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会员等级与权益表';

-- ----------------------------------------------------------------------------
-- 6. 用户积分账户表（version 乐观锁支撑并发积分变动）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_point` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '积分账户ID，主键',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '用户ID，逻辑外键关联 sys_user.id',
    `balance`       INT             NOT NULL DEFAULT 0 COMMENT '当前可用积分',
    `total_earned`  INT             NOT NULL DEFAULT 0 COMMENT '累计获取积分',
    `total_used`    INT             NOT NULL DEFAULT 0 COMMENT '累计消耗积分',
    `total_expired` INT             NOT NULL DEFAULT 0 COMMENT '累计过期积分',
    `version`       INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，每次变动自增',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户积分账户表';

-- ----------------------------------------------------------------------------
-- 7. 积分流水表
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `point_record` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '积分流水ID，主键',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '用户ID，逻辑外键关联 sys_user.id',
    `change_type`   TINYINT         NOT NULL COMMENT '变动类型：1-获取，2-消耗，3-过期，4-退款扣回',
    `change_value`  INT             NOT NULL COMMENT '变动积分值，获取为正，消耗/过期/扣回为负',
    `balance_after` INT             NOT NULL DEFAULT 0 COMMENT '变动后可用积分余额',
    `biz_type`      VARCHAR(50)     DEFAULT NULL COMMENT '业务类型：ORDER_PAY/ORDER_REFUND/POINT_DEDUCT/COUPON_EXCHANGE/REVIEW_REWARD/POINT_EXPIRE',
    `biz_no`        VARCHAR(64)     DEFAULT NULL COMMENT '关联业务编号，如订单号',
    `expire_time`   DATETIME        DEFAULT NULL COMMENT '该笔积分过期时间，用于定时任务',
    `remark`        VARCHAR(255)    DEFAULT NULL COMMENT '变动说明',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_biz` (`biz_type`, `biz_no`, `change_type`, `user_id`),
    KEY `idx_user_time` (`user_id`, `create_time`),
    KEY `idx_change_type` (`change_type`),
    KEY `idx_expire_time` (`expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='积分变动流水表';

-- ----------------------------------------------------------------------------
-- 8. 退票规则表（按全局/影院/电影/场次 + 距开场时间分档）
-- 匹配方式：距开场小时数 > hours_before_start_min 且 <= hours_before_start_max
--          精确到场次的规则优先级高于全局规则
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `refund_rule` (
    `id`                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '退票规则ID，主键',
    `rule_name`              VARCHAR(100)    NOT NULL COMMENT '规则名称',
    `scope_type`             TINYINT         NOT NULL DEFAULT 1 COMMENT '规则范围：1-全局，2-影院，3-电影，4-场次',
    `scope_id`               BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '范围对象ID，全局规则为 0',
    `hours_before_start_min` INT             NOT NULL DEFAULT 0 COMMENT '距开场小时数区间下限（不含）',
    `hours_before_start_max` INT             NOT NULL DEFAULT 99999 COMMENT '距开场小时数区间上限（含）',
    `fee_type`               TINYINT         NOT NULL DEFAULT 2 COMMENT '手续费类型：1-固定金额，2-按票价比例',
    `fee_value`              DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '固定手续费金额，单位：元',
    `fee_rate`               DECIMAL(5,4)    NOT NULL DEFAULT 0.0000 COMMENT '手续费比例，0.0500 表示票价的 5%',
    `min_fee`                DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '最低手续费，单位：元',
    `max_fee`                DECIMAL(10,2)   DEFAULT NULL COMMENT '最高手续费上限，单位：元，为空表示不限',
    `refundable`             TINYINT         NOT NULL DEFAULT 1 COMMENT '是否允许退票：0-否，1-是',
    `changeable`             TINYINT         NOT NULL DEFAULT 1 COMMENT '是否允许改签：0-否，1-是',
    `change_hours_before`    INT             NOT NULL DEFAULT 2 COMMENT '开场前多少小时仍允许改签',
    `coupon_return`          TINYINT         NOT NULL DEFAULT 1 COMMENT '退票后优惠券是否退回：0-作废，1-退回',
    `priority`               INT             NOT NULL DEFAULT 0 COMMENT '规则优先级，数值越大越优先',
    `status`                 TINYINT         NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
    `create_time`            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`                TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_scope` (`scope_type`, `scope_id`, `status`),
    KEY `idx_status_priority` (`status`, `priority`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='退票规则与手续费配置表';

-- ----------------------------------------------------------------------------
-- 9. 改签记录表
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `schedule_change` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '改签记录ID，主键',
    `change_no`       VARCHAR(32)     NOT NULL COMMENT '改签单号，唯一',
    `order_no`        VARCHAR(32)     NOT NULL COMMENT '原订单号，逻辑外键关联 orders.order_no',
    `user_id`         BIGINT UNSIGNED NOT NULL COMMENT '改签用户ID，逻辑外键关联 sys_user.id',
    `old_schedule_id` BIGINT UNSIGNED NOT NULL COMMENT '原场次ID，逻辑外键关联 schedule.id',
    `new_schedule_id` BIGINT UNSIGNED NOT NULL COMMENT '新场次ID，逻辑外键关联 schedule.id',
    `old_seat_ids`    VARCHAR(255)    DEFAULT NULL COMMENT '原座位ID列表，逗号分隔',
    `new_seat_ids`    VARCHAR(255)    DEFAULT NULL COMMENT '新座位ID列表，逗号分隔',
    `old_amount`      DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '原场次票价合计，单位：元',
    `new_amount`      DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '新场次票价合计，单位：元',
    `diff_amount`     DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '票价差额，正数需补差价，负数按规则退款，单位：元',
    `change_type`     TINYINT         NOT NULL DEFAULT 1 COMMENT '改签类型：1-平价改签，2-需补差价，3-需退款',
    `pay_status`      TINYINT         NOT NULL DEFAULT 0 COMMENT '差额处理状态：0-无需处理或待处理，1-已补差价，2-已退款',
    `change_count`    INT             NOT NULL DEFAULT 1 COMMENT '该订单第几次改签',
    `status`          TINYINT         NOT NULL DEFAULT 1 COMMENT '改签状态：1-成功，2-已撤销，3-失败',
    `operator_id`     BIGINT UNSIGNED DEFAULT NULL COMMENT '操作人ID，用户自助改签时为空',
    `remark`          VARCHAR(500)    DEFAULT NULL COMMENT '改签备注或失败原因',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '改签时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`         TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_change_no` (`change_no`),
    KEY `idx_order_no` (`order_no`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_new_schedule` (`new_schedule_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单改签记录表';

-- ----------------------------------------------------------------------------
-- 10. 评价点赞与举报表
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `review_like` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '点赞举报ID，主键',
    `review_id`   BIGINT UNSIGNED NOT NULL COMMENT '评价ID，逻辑外键关联 movie_review.id',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '用户ID，逻辑外键关联 sys_user.id',
    `like_type`   TINYINT         NOT NULL DEFAULT 1 COMMENT '类型：1-点赞，2-举报',
    `reason`      VARCHAR(255)    DEFAULT NULL COMMENT '举报原因，点赞时为空',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-有效，1-已取消点赞或已处理举报',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_review_user_type` (`review_id`, `user_id`, `like_type`),
    KEY `idx_review_id` (`review_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_like_type` (`like_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评价点赞与举报表';

-- ============================================================================
-- 二、扩展现有表字段（全部 ADD COLUMN，不改既有列）
-- ============================================================================

-- orders：优惠券、会员折扣、积分抵扣、改签次数、退票手续费
CALL `sp_add_column_if_absent`('orders', 'original_amount',  '`original_amount`  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT ''订单原始金额（优惠前），单位：元'' AFTER `total_amount`');
CALL `sp_add_column_if_absent`('orders', 'coupon_id',        '`coupon_id`        BIGINT UNSIGNED DEFAULT NULL COMMENT ''使用的优惠券ID，逻辑外键关联 coupon.id'' AFTER `refund_amount`');
CALL `sp_add_column_if_absent`('orders', 'user_coupon_id',   '`user_coupon_id`   BIGINT UNSIGNED DEFAULT NULL COMMENT ''使用的用户券ID，逻辑外键关联 user_coupon.id'' AFTER `coupon_id`');
CALL `sp_add_column_if_absent`('orders', 'discount_amount',  '`discount_amount`  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT ''优惠券优惠金额，单位：元'' AFTER `user_coupon_id`');
CALL `sp_add_column_if_absent`('orders', 'member_discount',  '`member_discount`  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT ''会员等级折扣减免金额，单位：元'' AFTER `discount_amount`');
CALL `sp_add_column_if_absent`('orders', 'point_deduct',     '`point_deduct`     DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT ''积分抵扣金额，单位：元'' AFTER `member_discount`');
CALL `sp_add_column_if_absent`('orders', 'point_used',       '`point_used`       INT NOT NULL DEFAULT 0 COMMENT ''本单消耗积分数'' AFTER `point_deduct`');
CALL `sp_add_column_if_absent`('orders', 'change_count',     '`change_count`     INT NOT NULL DEFAULT 0 COMMENT ''累计改签次数'' AFTER `point_used`');
CALL `sp_add_column_if_absent`('orders', 'refund_fee',       '`refund_fee`       DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT ''退票手续费，单位：元'' AFTER `change_count`');

-- sys_user：会员、成长值、积分、生日、最后登录、登录风控
CALL `sp_add_column_if_absent`('sys_user', 'member_level_id', '`member_level_id`  BIGINT UNSIGNED DEFAULT NULL COMMENT ''会员等级ID，逻辑外键关联 member_level.id'' AFTER `gender`');
CALL `sp_add_column_if_absent`('sys_user', 'growth_value',    '`growth_value`     INT NOT NULL DEFAULT 0 COMMENT ''会员成长值，用于等级升级'' AFTER `member_level_id`');
CALL `sp_add_column_if_absent`('sys_user', 'points',          '`points`           INT NOT NULL DEFAULT 0 COMMENT ''当前可用积分，冗余自 user_point.balance'' AFTER `growth_value`');
CALL `sp_add_column_if_absent`('sys_user', 'birthday',        '`birthday`         DATE DEFAULT NULL COMMENT ''出生日期'' AFTER `points`');
CALL `sp_add_column_if_absent`('sys_user', 'last_login_time', '`last_login_time`  DATETIME DEFAULT NULL COMMENT ''最后登录时间'' AFTER `birthday`');
CALL `sp_add_column_if_absent`('sys_user', 'login_fail_count','`login_fail_count` INT NOT NULL DEFAULT 0 COMMENT ''连续登录失败次数，达到阈值临时锁定'' AFTER `last_login_time`');
CALL `sp_add_column_if_absent`('sys_user', 'lock_until',      '`lock_until`       DATETIME DEFAULT NULL COMMENT ''账号临时锁定截止时间'' AFTER `login_fail_count`');

-- movie：标签、评分人数、预告片
CALL `sp_add_column_if_absent`('movie', 'tags',        '`tags`        VARCHAR(255) DEFAULT NULL COMMENT ''电影标签，多个以逗号分隔'' AFTER `language`');
CALL `sp_add_column_if_absent`('movie', 'score_count', '`score_count` INT NOT NULL DEFAULT 0 COMMENT ''评分人数，用于计算综合评分与好评率'' AFTER `score`');
CALL `sp_add_column_if_absent`('movie', 'trailer_url', '`trailer_url` VARCHAR(255) DEFAULT NULL COMMENT ''预告片地址'' AFTER `poster_url`');

-- schedule：场次类型、语言版本、可退可改签、售票状态
CALL `sp_add_column_if_absent`('schedule', 'schedule_type',    '`schedule_type`    TINYINT NOT NULL DEFAULT 1 COMMENT ''场次类型：1-普通场，2-首映场，3-IMAX，4-特惠场'' AFTER `price`');
CALL `sp_add_column_if_absent`('schedule', 'language_version', '`language_version` VARCHAR(50) DEFAULT NULL COMMENT ''语言版本，如普通话原声、英语原声'' AFTER `schedule_type`');
CALL `sp_add_column_if_absent`('schedule', 'refundable',       '`refundable`       TINYINT NOT NULL DEFAULT 1 COMMENT ''是否可退票：0-否，1-是'' AFTER `language_version`');
CALL `sp_add_column_if_absent`('schedule', 'changeable',       '`changeable`       TINYINT NOT NULL DEFAULT 1 COMMENT ''是否可改签：0-否，1-是'' AFTER `refundable`');
CALL `sp_add_column_if_absent`('schedule', 'sale_status',      '`sale_status`      TINYINT NOT NULL DEFAULT 1 COMMENT ''售票状态：1-售票中，2-停售，3-售罄'' AFTER `changeable`');

-- payment_record：支付渠道、失败原因
CALL `sp_add_column_if_absent`('payment_record', 'pay_channel', '`pay_channel` VARCHAR(30) DEFAULT NULL COMMENT ''支付渠道：MOCK/ALIPAY_SANDBOX/ALIPAY_MOCK/WECHAT'' AFTER `pay_method`');
CALL `sp_add_column_if_absent`('payment_record', 'fail_reason', '`fail_reason` VARCHAR(500) DEFAULT NULL COMMENT ''支付失败原因或网关错误码'' AFTER `callback_time`');

-- refund_record：手续费、渠道、流水号、预计可退与到账时间
CALL `sp_add_column_if_absent`('refund_record', 'fee',                   '`fee`                   DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT ''退票手续费，单位：元'' AFTER `amount`');
CALL `sp_add_column_if_absent`('refund_record', 'expected_amount',       '`expected_amount`       DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT ''申请时预计可退金额（扣除手续费前展示用），单位：元'' AFTER `fee`');
CALL `sp_add_column_if_absent`('refund_record', 'refund_channel',        '`refund_channel`        VARCHAR(30) DEFAULT NULL COMMENT ''退款渠道：ORIGINAL/MOCK/ALIPAY_SANDBOX'' AFTER `refund_status`');
CALL `sp_add_column_if_absent`('refund_record', 'refund_transaction_no', '`refund_transaction_no` VARCHAR(64) DEFAULT NULL COMMENT ''退款渠道流水号'' AFTER `refund_channel`');
CALL `sp_add_column_if_absent`('refund_record', 'arrive_time',           '`arrive_time`           DATETIME DEFAULT NULL COMMENT ''预计或实际到账时间'' AFTER `audit_time`');

-- movie_review：图片、回复、点赞数、举报数、奖励积分、置顶
CALL `sp_add_column_if_absent`('movie_review', 'images',        '`images`        VARCHAR(1000) DEFAULT NULL COMMENT ''评价图片URL列表，多个以逗号分隔'' AFTER `content`');
CALL `sp_add_column_if_absent`('movie_review', 'parent_id',     '`parent_id`     BIGINT UNSIGNED DEFAULT NULL COMMENT ''父评价ID，用于回复，顶级评价为空'' AFTER `order_id`');
CALL `sp_add_column_if_absent`('movie_review', 'like_count',    '`like_count`    INT NOT NULL DEFAULT 0 COMMENT ''点赞数'' AFTER `status`');
CALL `sp_add_column_if_absent`('movie_review', 'reply_count',   '`reply_count`   INT NOT NULL DEFAULT 0 COMMENT ''回复数'' AFTER `like_count`');
CALL `sp_add_column_if_absent`('movie_review', 'report_count',  '`report_count`  INT NOT NULL DEFAULT 0 COMMENT ''被举报次数'' AFTER `reply_count`');
CALL `sp_add_column_if_absent`('movie_review', 'reward_points', '`reward_points` INT NOT NULL DEFAULT 0 COMMENT ''发表评价奖励积分数'' AFTER `report_count`');
CALL `sp_add_column_if_absent`('movie_review', 'is_top',        '`is_top`        TINYINT NOT NULL DEFAULT 0 COMMENT ''是否置顶热门评论：0-否，1-是'' AFTER `reward_points`');

-- sys_message（复用为站内消息表）：已读时间、业务类型、扩展参数
CALL `sp_add_column_if_absent`('sys_message', 'read_time', '`read_time` DATETIME DEFAULT NULL COMMENT ''阅读时间'' AFTER `is_read`');
CALL `sp_add_column_if_absent`('sys_message', 'biz_type',  '`biz_type`  VARCHAR(50) DEFAULT NULL COMMENT ''业务场景：ORDER_PAY/TICKET_ISSUE/ORDER_REFUND/ORDER_CANCEL/SCHEDULE_START/COUPON_EXPIRE/SYSTEM'' AFTER `biz_no`');
CALL `sp_add_column_if_absent`('sys_message', 'extra',     '`extra`     VARCHAR(255) DEFAULT NULL COMMENT ''扩展参数JSON，如跳转路由'' AFTER `biz_type`');

-- operation_log（复用为审计日志表）：traceId、角色、HTTP 方法
CALL `sp_add_column_if_absent`('operation_log', 'trace_id',    '`trace_id`    VARCHAR(64) DEFAULT NULL COMMENT ''链路追踪ID，串联一次请求的所有日志'' AFTER `username`');
CALL `sp_add_column_if_absent`('operation_log', 'role_code',   '`role_code`   VARCHAR(50) DEFAULT NULL COMMENT ''操作人角色编码'' AFTER `trace_id`');
CALL `sp_add_column_if_absent`('operation_log', 'http_method', '`http_method` VARCHAR(10) DEFAULT NULL COMMENT ''HTTP 请求方法：GET/POST/PUT/DELETE'' AFTER `request_url`');

-- ============================================================================
-- 三、补充索引（统计、联查、定时任务扫描）
-- ============================================================================
CALL `sp_add_index_if_absent`('orders',         'idx_coupon_id',      'KEY `idx_coupon_id` (`coupon_id`)');
CALL `sp_add_index_if_absent`('orders',         'idx_create_time',    'KEY `idx_create_time` (`create_time`)');
CALL `sp_add_index_if_absent`('orders',         'idx_user_coupon_id', 'KEY `idx_user_coupon_id` (`user_coupon_id`)');
CALL `sp_add_index_if_absent`('sys_user',       'idx_member_level',   'KEY `idx_member_level` (`member_level_id`)');
CALL `sp_add_index_if_absent`('movie',          'idx_score_count',    'KEY `idx_score_count` (`score`, `score_count`)');
CALL `sp_add_index_if_absent`('payment_record', 'idx_pay_time',       'KEY `idx_pay_time` (`pay_time`)');
CALL `sp_add_index_if_absent`('payment_record', 'idx_pay_channel',    'KEY `idx_pay_channel` (`pay_channel`)');
CALL `sp_add_index_if_absent`('refund_record',  'idx_audit_time',     'KEY `idx_audit_time` (`audit_time`)');
CALL `sp_add_index_if_absent`('movie_review',   'idx_parent_id',      'KEY `idx_parent_id` (`parent_id`)');
CALL `sp_add_index_if_absent`('sys_message',    'idx_user_biz_type',  'KEY `idx_user_biz_type` (`user_id`, `biz_type`)');
CALL `sp_add_index_if_absent`('operation_log',  'idx_trace_id',       'KEY `idx_trace_id` (`trace_id`)');

-- ============================================================================
-- 四、初始化 / 测试数据（幂等）
-- ============================================================================

-- 4.1 角色细分：运营人员、财务人员（不改变原有 ADMIN=1、USER=2）
INSERT INTO `sys_role` (`id`, `code`, `name`, `description`, `status`) VALUES
(3, 'OPERATOR', '运营人员', '负责电影、排片、优惠券、内容、会员与座位等运营配置', 1),
(4, 'FINANCE',  '财务人员', '负责订单、退票审核、退票规则、统计导出与日志审计', 1)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `description` = VALUES(`description`);

-- 4.2 新增权限项（从 100 起编号，避开 data.sql 已有的 1-26）
INSERT INTO `sys_permission` (`id`, `parent_id`, `code`, `name`, `type`, `path`, `sort`, `status`) VALUES
(100, 0,   'coupon:manage',       '优惠券管理',     1, '/admin/coupons',          9,  1),
(101, 100, 'coupon:add',          '创建优惠券',     2, NULL,                     1,  1),
(102, 100, 'coupon:edit',         '编辑优惠券',     2, NULL,                     2,  1),
(103, 100, 'coupon:delete',       '作废优惠券',     2, NULL,                     3,  1),
(104, 0,   'member:manage',       '会员与积分',     1, '/admin/members',         10, 1),
(105, 104, 'point:adjust',        '积分调整',       2, NULL,                     1,  1),
(106, 104, 'point:record',        '积分流水查询',   2, NULL,                     2,  1),
(107, 0,   'message:manage',      '消息通知',       1, '/admin/messages',        11, 1),
(108, 107, 'message:send',        '发送消息',       2, NULL,                     1,  1),
(109, 0,   'refund_rule:manage',  '退票规则',       1, '/admin/refund-rules',    12, 1),
(110, 109, 'refund_rule:edit',    '配置退票规则',   2, NULL,                     1,  1),
(111, 0,   'schedule:calendar',   '排片日历',       1, '/admin/calendar',       13, 1),
(112, 111, 'schedule:batch',      '批量排片与复制', 2, NULL,                     1,  1),
(113, 0,   'seat:manage',         '座位管理',       1, '/admin/seats',          14, 1),
(114, 113, 'seat:batch',          '批量生成座位',   2, NULL,                     1,  1),
(115, 0,   'log:view',            '操作日志',       1, '/admin/logs',           15, 1),
(116, 115, 'log:detail',          '日志详情',       2, NULL,                     1,  1),
(117, 0,   'export:data',         '数据导出',       1, '/admin/export',         16, 1),
(118, 117, 'export:order',        '订单导出',       2, NULL,                     1,  1),
(119, 117, 'export:user',         '用户导出',       2, NULL,                     2,  1),
(120, 117, 'export:movie',        '电影导出',       2, NULL,                     3,  1),
(121, 117, 'export:refund',       '退票记录导出',   2, NULL,                     4,  1),
(122, 0,   'order:change:audit',  '改签审核',       2, NULL,                     5,  1),
(123, 0,   'user:favorite',       '收藏与想看',     1, '/profile/favorites',    2,  1),
(124, 0,   'user:coupon',         '我的优惠券',     1, '/profile/coupons',      3,  1),
(125, 0,   'user:message',        '消息中心',       1, '/profile/messages',     4,  1),
(126, 0,   'user:change',         '申请改签',       2, NULL,                     6,  1)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `path` = VALUES(`path`);

-- 4.3 角色权限分配（INSERT IGNORE 依赖 uk_role_permission 去重）
INSERT IGNORE INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 1, `id` FROM `sys_permission` WHERE `id` BETWEEN 100 AND 122;
INSERT IGNORE INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 3, `id` FROM `sys_permission` WHERE `id` BETWEEN 100 AND 114 OR `id` = 122;
INSERT IGNORE INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 4, `id` FROM `sys_permission` WHERE `id` IN (4, 16, 17, 109, 110, 115, 116, 117, 118, 119, 120, 121);
INSERT IGNORE INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 2, `id` FROM `sys_permission` WHERE `id` BETWEEN 123 AND 126;

-- 4.4 会员等级
INSERT INTO `member_level`
(`id`, `code`, `name`, `level_value`, `min_growth`, `min_amount`, `min_orders`, `discount_rate`, `point_rate`, `refund_fee_waive`, `priority_booking`, `benefits`, `sort`, `status`) VALUES
(1, 'NORMAL',  '普通会员', 1, 0,     0.00,    0,  10.00, 1.00, 0, 0, '基础购票权益；积分按基础倍率累积', 0, 1),
(2, 'SILVER',  '银卡会员', 2, 500,   300.00,  3,  9.50,  1.20, 0, 1, '9.5折购票；1.2倍积分；优先购票',   1, 1),
(3, 'GOLD',    '金卡会员', 3, 2000,  1000.00, 10, 9.00,  1.50, 1, 1, '9折购票；1.5倍积分；免退票手续费；优先购票', 2, 1),
(4, 'DIAMOND', '钻石会员', 4, 8000,  4000.00, 30, 8.50,  2.00, 1, 1, '8.5折购票；2倍积分；免手续费；专属客服', 3, 1)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `benefits` = VALUES(`benefits`);

-- 4.5 优惠券
INSERT INTO `coupon`
(`id`, `name`, `coupon_type`, `face_value`, `discount_rate`, `min_amount`, `max_discount`, `scope_type`, `scope_ids`, `total_count`, `received_count`, `per_user_limit`, `valid_type`, `start_time`, `end_time`, `valid_days`, `status`, `description`) VALUES
(1, '新用户满50减10',   1, 10.00, NULL, 50.00, NULL,  1, NULL,  1000, 3, 1, 1, '2026-01-01 00:00:00', '2027-12-31 23:59:59', NULL, 1, '订单满50元可用，全场通用'),
(2, '周末8.5折券',      2, 0.00,  8.50, 30.00, 30.00, 1, NULL,  500,  2, 1, 1, '2026-01-01 00:00:00', '2027-12-31 23:59:59', NULL, 1, '最高优惠30元，折扣券'),
(3, '20元无门槛代金券', 3, 20.00, NULL, 0.00,  NULL,  1, NULL,  300,  1, 1, 1, '2026-01-01 00:00:00', '2027-12-31 23:59:59', NULL, 1, '无门槛直接抵扣20元'),
(4, '限时抢购立减15',   4, 15.00, NULL, 60.00, NULL,  1, NULL,  200,  1, 1, 1, '2026-12-20 00:00:00', '2026-12-31 23:59:59', NULL, 1, '限时活动券，满60元可用'),
(5, '星际回响专属券',   1, 12.00, NULL, 40.00, NULL,  2, '1',   500,  1, 2, 1, '2026-01-01 00:00:00', '2027-12-31 23:59:59', NULL, 1, '仅指定电影可用，每人限领2张')
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `description` = VALUES(`description`);

-- 4.6 用户券（未使用 / 已使用 / 已过期 三种状态，覆盖测试场景）
INSERT IGNORE INTO `user_coupon`
(`id`, `user_id`, `coupon_id`, `coupon_no`, `status`, `order_no`, `receive_time`, `use_time`, `expire_time`) VALUES
(1, 2, 1, 'UC20261223000001', 0, NULL, '2026-12-20 10:00:00', NULL,                  '2027-12-31 23:59:59'),
(2, 2, 2, 'UC20261223000002', 0, NULL, '2026-12-21 11:20:00', NULL,                  '2027-12-31 23:59:59'),
(3, 2, 4, 'UC20261223000003', 2, NULL, '2026-12-20 09:00:00', NULL,                  '2026-12-22 23:59:59'),
(4, 3, 1, 'UC20261223000004', 1, NULL, '2026-12-22 14:00:00', '2026-12-23 12:10:00', '2027-12-31 23:59:59'),
(5, 3, 5, 'UC20261223000005', 0, NULL, '2026-12-22 15:30:00', NULL,                  '2027-12-31 23:59:59'),
(6, 4, 3, 'UC20261223000006', 0, NULL, '2026-12-23 08:05:00', NULL,                  '2027-12-31 23:59:59');

-- 4.7 退票规则（全局三档 + 影院专属一档，演示精确范围优先）
INSERT INTO `refund_rule`
(`id`, `rule_name`, `scope_type`, `scope_id`, `hours_before_start_min`, `hours_before_start_max`, `fee_type`, `fee_value`, `fee_rate`, `min_fee`, `max_fee`, `refundable`, `changeable`, `change_hours_before`, `coupon_return`, `priority`, `status`) VALUES
(1, '全局：开场24小时以上免手续费', 1, 0, 24, 99999, 2, 0.00, 0.0000, 0.00, 0.00,  1, 1, 2, 1, 0,  1),
(2, '全局：开场2至24小时收5%',     1, 0, 2,  24,    2, 0.00, 0.0500, 0.00, 50.00, 1, 1, 2, 1, 0,  1),
(3, '全局：开场2小时内收20%',      1, 0, 0,  2,     2, 0.00, 0.2000, 0.00, 100.00,1, 0, 2, 0, 0,  1),
(4, '影院专属：24小时以上免手续费', 2, 1, 24, 99999, 2, 0.00, 0.0000, 0.00, 0.00,  1, 1, 2, 1, 10, 1)
ON DUPLICATE KEY UPDATE `rule_name` = VALUES(`rule_name`), `fee_rate` = VALUES(`fee_rate`);

-- 4.8 积分账户与流水
INSERT INTO `user_point` (`user_id`, `balance`, `total_earned`, `total_used`, `total_expired`, `version`) VALUES
(1, 0,   0,   0,   0, 0),
(2, 320, 420, 100, 0, 0),
(3, 150, 150, 0,   0, 0),
(4, 60,  60,  0,   0, 0),
(5, 0,   0,   0,   0, 0)
ON DUPLICATE KEY UPDATE `user_id` = VALUES(`user_id`);

INSERT IGNORE INTO `point_record`
(`user_id`, `change_type`, `change_value`, `balance_after`, `biz_type`, `biz_no`, `remark`, `create_time`) VALUES
(2, 1, 120, 120, 'ORDER_PAY',       'MT202612231416346729', '支付成功获得积分',   '2026-12-23 12:00:00'),
(2, 1, 300, 420, 'REVIEW_REWARD',   'REVIEW_BONUS_2',       '发表优质评价奖励',   '2026-12-22 18:30:00'),
(2, 2, -100, 320, 'POINT_DEDUCT',   'POINT_DEDUCT_2',       '下单积分抵扣',       '2026-12-23 13:00:00'),
(3, 1, 150, 150, 'ORDER_PAY',       'MT202612231416346730', '支付成功获得积分',   '2026-12-23 12:20:00'),
(4, 1, 60,  60,  'COUPON_EXCHANGE', 'COUPON_EX_4',          '积分兑换优惠券',     '2026-12-21 09:00:00');

-- 4.9 站内消息（覆盖支付/出票/退票/券到期/即将开场等场景）
INSERT INTO `sys_message` (`user_id`, `title`, `content`, `msg_type`, `is_read`, `biz_no`, `read_time`, `biz_type`, `extra`)
SELECT 2, '支付成功', '您的订单已支付成功，电子票正在生成中', 2, 1, 'MT202612231416346729', '2026-12-23 12:01:00', 'ORDER_PAY', '/orders/MT202612231416346729'
WHERE NOT EXISTS (SELECT 1 FROM `sys_message` WHERE `user_id` = 2 AND `biz_no` = 'MT202612231416346729' AND `biz_type` = 'ORDER_PAY');
INSERT INTO `sys_message` (`user_id`, `title`, `content`, `msg_type`, `is_read`, `biz_no`, `biz_type`, `extra`)
SELECT 2, '出票成功', '电子票已生成，请在开场前出示二维码核销', 1, 0, 'MT202612231416346729', 'TICKET_ISSUE', '/orders/MT202612231416346729'
WHERE NOT EXISTS (SELECT 1 FROM `sys_message` WHERE `user_id` = 2 AND `biz_no` = 'MT202612231416346729' AND `biz_type` = 'TICKET_ISSUE');
INSERT INTO `sys_message` (`user_id`, `title`, `content`, `msg_type`, `is_read`, `biz_no`, `biz_type`, `extra`)
SELECT 2, '优惠券即将到期', '您的限时抢购立减15券即将到期，请及时使用', 4, 0, 'UC20261223000003', 'COUPON_EXPIRE', '/profile/coupons'
WHERE NOT EXISTS (SELECT 1 FROM `sys_message` WHERE `user_id` = 2 AND `biz_no` = 'UC20261223000003' AND `biz_type` = 'COUPON_EXPIRE');
INSERT INTO `sys_message` (`user_id`, `title`, `content`, `msg_type`, `is_read`, `biz_no`, `biz_type`, `extra`)
SELECT 3, '电影即将开场', '您购买的场次将于2小时后开场，请提前到场', 1, 0, 'SCHEDULE_REMIND_3', 'SCHEDULE_START', '/orders'
WHERE NOT EXISTS (SELECT 1 FROM `sys_message` WHERE `user_id` = 3 AND `biz_no` = 'SCHEDULE_REMIND_3');

-- 4.10 系统配置（只补说明，不覆盖已有配置值）
INSERT INTO `sys_config` (`config_key`, `config_value`, `config_desc`) VALUES
('order.lock.minutes',        '15',   '锁座时长（分钟），超时自动释放座位'),
('order.pay.timeout.minutes', '15',   '订单支付时限（分钟）'),
('order.max.seats',           '6',    '单笔订单最多可购座位数'),
('order.change.max.times',    '2',    '单笔订单最大改签次数'),
('point.per.yuan',            '1',    '每消费1元获得的基础积分'),
('point.deduct.per.point',    '0.01', '每积分可抵扣金额（元）'),
('point.expire.days',         '365',  '积分有效期（天）'),
('security.captcha.enabled',  'false','是否开启图形验证码'),
('security.login.max.fail',   '5',    '连续登录失败锁定阈值'),
('security.login.lock.minutes','15',  '账号临时锁定时长（分钟）'),
('rate.limit.qps',            '20',   '单用户接口限流阈值（每秒请求数）'),
('refund.coupon.return',      'true', '退票后优惠券是否默认退回'),
('review.reward.points',      '10',   '发表评价奖励积分')
ON DUPLICATE KEY UPDATE `config_desc` = VALUES(`config_desc`);

-- 4.11 用户 / 电影 / 评价示例数据回填
UPDATE `sys_user` SET `member_level_id` = 3, `growth_value` = 2200, `points` = 320,
                      `birthday` = '1998-05-20', `last_login_time` = '2026-12-23 14:00:00'
WHERE `id` = 2 AND `member_level_id` IS NULL;
UPDATE `sys_user` SET `member_level_id` = 2, `growth_value` = 620,  `points` = 150 WHERE `id` = 3 AND `member_level_id` IS NULL;
UPDATE `sys_user` SET `member_level_id` = 1, `growth_value` = 60,   `points` = 60  WHERE `id` = 4 AND `member_level_id` IS NULL;
UPDATE `sys_user` SET `member_level_id` = 1, `growth_value` = 0,    `points` = 0   WHERE `id` = 5 AND `member_level_id` IS NULL;

UPDATE `movie` SET `tags` = '科幻,冒险,视效', `score_count` = 1286, `trailer_url` = NULL WHERE `id` = 1 AND `tags` IS NULL;
UPDATE `movie` SET `tags` = '剧情,温情',       `score_count` = 862,  `trailer_url` = NULL WHERE `id` = 2 AND `tags` IS NULL;
UPDATE `movie` SET `tags` = '动作,悬疑',       `score_count` = 654,  `trailer_url` = NULL WHERE `id` = 3 AND `tags` IS NULL;
UPDATE `movie` SET `tags` = '动画,合家欢',     `score_count` = 431,  `trailer_url` = NULL WHERE `id` = 4 AND `tags` IS NULL;
UPDATE `movie` SET `tags` = '爱情,文艺',       `score_count` = 298,  `trailer_url` = NULL WHERE `id` = 5 AND `tags` IS NULL;

UPDATE `schedule` SET `schedule_type` = 1, `language_version` = '普通话', `refundable` = 1, `changeable` = 1, `sale_status` = 1
WHERE `schedule_type` = 1 AND `language_version` IS NULL;
UPDATE `orders` SET `original_amount` = `total_amount` WHERE `original_amount` = 0.00 AND `total_amount` > 0.00;

-- 评价增强数据：图片评价、回复、奖励积分、置顶
UPDATE `movie_review` SET `like_count` = 12, `reply_count` = 1, `images` = '/uploads/review/demo_1.jpg',
                          `reward_points` = 10, `is_top` = 1
WHERE `id` = 1 AND `images` IS NULL;
UPDATE `movie_review` SET `like_count` = 5, `reward_points` = 10 WHERE `id` = 2 AND `reward_points` = 0;
INSERT INTO `movie_review` (`movie_id`, `user_id`, `order_id`, `parent_id`, `rating`, `content`, `status`, `reward_points`, `create_time`)
SELECT 1, 3, NULL, 1, 5, '同意楼上，IMAX 厅的音效确实震撼，值得二刷', 1, 0, '2026-12-22 20:15:00'
WHERE NOT EXISTS (SELECT 1 FROM `movie_review` WHERE `parent_id` = 1 AND `user_id` = 3);
INSERT IGNORE INTO `review_like` (`review_id`, `user_id`, `like_type`, `reason`) VALUES
(1, 3, 1, NULL),
(1, 4, 1, NULL),
(2, 2, 1, NULL),
(3, 5, 2, '内容疑似剧透');

-- 收藏与想看示例数据
INSERT IGNORE INTO `user_favorite` (`user_id`, `movie_id`, `create_time`) VALUES
(2, 1, '2026-12-20 09:30:00'), (2, 3, '2026-12-21 16:40:00'), (3, 1, '2026-12-22 10:00:00');
INSERT IGNORE INTO `user_wish` (`user_id`, `movie_id`, `create_time`) VALUES
(2, 2, '2026-12-20 09:35:00'), (3, 4, '2026-12-22 10:05:00'), (4, 5, '2026-12-23 08:10:00');

-- ============================================================================
-- 五、清理辅助存储过程与结果核对
-- ============================================================================
DROP PROCEDURE IF EXISTS `sp_add_column_if_absent`;
DROP PROCEDURE IF EXISTS `sp_add_index_if_absent`;

-- 核对用（可选执行）：
-- SELECT TABLE_NAME, TABLE_COMMENT FROM information_schema.TABLES
--   WHERE TABLE_SCHEMA = 'movie_ticket' ORDER BY TABLE_NAME;
-- SELECT COUNT(*) AS table_count FROM information_schema.TABLES WHERE TABLE_SCHEMA = 'movie_ticket';
-- SELECT 'coupon','member_level','refund_rule','user_coupon','user_point','point_record' AS module,
--        (SELECT COUNT(*) FROM coupon), (SELECT COUNT(*) FROM member_level),
--        (SELECT COUNT(*) FROM refund_rule), (SELECT COUNT(*) FROM user_coupon),
--        (SELECT COUNT(*) FROM user_point), (SELECT COUNT(*) FROM point_record);
-- ============================================================================
-- V2 完成：新建 10 张表、扩展 9 张现有表、补充 11 个索引、写入初始化测试数据
-- ============================================================================
