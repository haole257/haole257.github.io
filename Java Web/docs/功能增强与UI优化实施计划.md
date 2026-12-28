# 功能丰富 + UI 优化：优先级清单与实施计划

> 版本：V2 增强规划（2026-12-23）
> 基线：现有系统已跑通「注册登录 → 电影浏览 → 影院影厅 → 排片 → 选座 → 下单 → 模拟/支付宝沙箱支付 → 退票 → 订单查询 → 基础后台管理」，后端 11 个 Controller、前端 12 个用户端页面 + 4 个管理端页面、MySQL 23 张表。
> 约束：**前后端分离架构不变、原有接口路径不变、统一响应 `{code,message,data}` 不变、订单状态枚举不变、数据库不删表不删字段**；所有增量以「新增 + 扩展」方式落地。

---

## 0. 本轮交付范围与确认点

按你要求的「每次只完成一个模块，先输出设计方案，再输出代码，等待确认后继续」，本轮完成：

| 序号 | 交付物 | 状态 |
|---|---|---|
| 第一步 | 功能增强清单、优先级、数据库增量设计、页面改造方案（本文档） | ✅ 已输出 |
| 第二步 | 新增数据库表、字段扩展、索引、初始化数据、增量 SQL | ✅ 已输出 `V2__feature_enhancement.sql`，并在真实库执行验证 |

**下一步等待你确认后，才进入第三步「用户端 UI 改造方案」**。本轮不改动任何 Java/Vue 业务代码，不碰正在运行的 8080 服务，支付宝沙箱链路零回归。

---

## 1. 现状盘点（避免重复造轮子）

### 1.1 数据库：23 张表

| 类别 | 已有表 |
|---|---|
| 权限 | `sys_user`、`sys_role`、`sys_user_role`、`sys_permission`、`sys_role_permission` |
| 影片内容 | `movie_category`、`movie`、`movie_review`、`notice`、`banner` |
| 影院场次 | `cinema`、`hall`、`seat`、`schedule`、`schedule_seat` |
| 交易 | `orders`、`order_item`、`payment_record`、`refund_record`、`ticket` |
| 系统 | `operation_log`、`sys_message`、`sys_config` |

### 1.2 已经具备、可直接复用的能力

| 需求点 | 现状 | 结论 |
|---|---|---|
| 首页轮播图、公告通知、分类筛选 | `banner` / `notice` / `movie_category` 已有表且有初始化数据 | 无需建表，补接口 + 前端区块 |
| 站内消息、未读数、已读 | `sys_message` 已有（`user_id`/`is_read`/`msg_type`/`biz_no`） | **复用扩展**，不新建 `message` 表 |
| 操作日志与审计 | `operation_log` 已有 + `OperationLogAspect` 切面已覆盖全部 Controller | **复用扩展**，不新建 `operation_log` 表 |
| 动态菜单 / 菜单权限 | `sys_permission`、`sys_role_permission` 已有 26 条权限 | 追加权限项与角色，无需改表 |
| 退票规则可配置 | `sys_config` 已有 | 复杂分档规则另建 `refund_rule`，简单开关继续用 `sys_config` |
| 评价星级 / 审核 / 隐藏 | `movie_review` 已有 `rating`/`content`/`status`/`audit_*` | **扩展字段**，不新建评价表 |
| 座位维修状态 | `schedule_seat.status=4` 已支持 | 座位管理页直接复用 |
| 支付流水号 / 回调时间 / 支付方式 | `payment_record` 已有 `transaction_no`/`callback_time`/`pay_method` | 仅补「支付失败原因」「支付渠道」 |
| 退款审核人 / 审核时间 | `refund_record` 已有 `audit_user_id`/`audit_time` | 仅补手续费、渠道、流水号 |
| 用户头像 / 性别 | `sys_user` 已有 `avatar`/`gender` | 仅补生日、最后登录、会员等级、成长值、积分 |
| 电影语言 / 上映状态 / 热度 / 评分 | `movie` 已有 `language`/`status`/`hot`/`score` | 仅补标签、评分人数、预告片 |
| 场次售票状态 | `schedule.status` 已有 | 仅补场次类型、语言版本、可退/可改签标记 |

### 1.3 当前短板

- 角色只有 `ADMIN` / `USER` 两种（`RoleEnum`），前端管理端菜单写死在 `router/index.js`，后端仅靠 `isAdmin` 粗粒度判断。
- 无 Redis：锁座靠 `schedule_seat.version` 乐观锁 + `@Scheduled` 超时任务，缓存/限流/分布式锁能力缺失。
- 前端仅 1 个公共组件 `QrCode.vue`，样式与逻辑在各页面重复。
- 无验证码、登录失败锁定、traceId、XSS 过滤、限流、Excel 导出。
- 用户端无收藏、优惠券、会员积分、消息中心、改签、支付结果页；管理端仅有看板/用户/订单/退票 4 页。

---

## 2. 需求差距矩阵：12 张新表的实际映射

| 你要求的新增表 | 落地方式 | 说明 |
|---|---|---|
| `user_favorite` | ✅ 新建 | 收藏 |
| `user_wish` | ✅ 新建 | 想看 |
| `coupon` | ✅ 新建 | 优惠券定义（满减/折扣/代金/限时） |
| `user_coupon` | ✅ 新建 | 用户券包（领取/使用/过期/退回） |
| `member_level` | ✅ 新建 | 会员等级与权益 |
| `user_point` | ✅ 新建 | 积分账户（带 `version` 乐观锁） |
| `point_record` | ✅ 新建 | 积分流水（获取/消耗/过期/退款扣回） |
| `message` | ♻️ 复用 `sys_message` 扩展 | 避免双写与数据分裂；新增 `read_time`/`biz_type`/`extra` |
| `refund_rule` | ✅ 新建 | 分档退票规则（按电影/影院/场次/全局） |
| `schedule_change` | ✅ 新建 | 改签记录与差价 |
| `review_like` | ✅ 新建 | 点赞 + 举报（同一张表用 `like_type` 区分） |
| `operation_log` | ♻️ 复用已有表扩展 | 新增 `trace_id`/`role_code`/`http_method` |

**实际新建 10 张表 + 复用扩展 2 张表**，另扩展 9 张现有表字段。全部满足 InnoDB、utf8mb4、中文注释、DECIMAL 金额、DATETIME 时间、逻辑外键（不建物理外键）、中文注释与索引要求。

### 扩展字段清单（全部 `ADD COLUMN`，不改既有列类型/含义）

| 表 | 新增字段 |
|---|---|
| `orders` | `original_amount`、`coupon_id`、`user_coupon_id`、`discount_amount`、`member_discount`、`point_deduct`、`point_used`、`change_count`、`refund_fee` |
| `sys_user` | `member_level_id`、`growth_value`、`points`、`birthday`、`last_login_time`、`login_fail_count`、`lock_until` |
| `movie` | `tags`、`score_count`、`trailer_url` |
| `schedule` | `schedule_type`、`language_version`、`refundable`、`changeable`、`sale_status` |
| `payment_record` | `pay_channel`、`fail_reason` |
| `refund_record` | `fee`、`refund_channel`、`refund_transaction_no`、`expected_amount`、`arrive_time` |
| `movie_review` | `images`、`parent_id`、`like_count`、`reply_count`、`report_count`、`reward_points`、`top` |
| `sys_message` | `read_time`、`biz_type`、`extra` |
| `operation_log` | `trace_id`、`role_code`、`http_method` |

> 兼容性保证：`data.sql` 的所有 INSERT 均为**显式列名**写法，新增列全部 `DEFAULT NULL` 或带默认值，重复执行 `schema.sql` + `data.sql` + `V2` 不会因列数不匹配报错；现有 MyBatis 实体不加新字段也能正常映射多出的列。

---

## 3. 优先级清单

排序依据：**地基 > 用户端高频链路 > 管理端运营 > 工程化**；同时兼顾毕业设计/答辩的可演示性（每一批都能独立演示一个完整闭环）。

### P0 — 地基（必须先做，否则后续全部返工）

| 项 | 内容 | 依赖 | 风险 |
|---|---|---|---|
| P0-1 | 数据库增量 `V2__feature_enhancement.sql`（本轮已交付） | 无 | 低，纯新增 |
| P0-2 | 设计令牌 + 全局样式基座（深色影院配色、圆角/阴影/间距/字号、响应式断点）、公共组件骨架 | P0-1 | 中，需保证现有页面不回归 |
| P0-3 | 权限模型细分：`OPERATOR`/`FINANCE` 角色、`@RequirePermission` 注解 + 拦截器、动态菜单与路由权限 | P0-1 | 中，需保证 `ADMIN` 全放行、旧接口不变 |
| P0-4 | 统一响应/异常增强：traceId、错误分类、`XSS` 过滤、分页上限、幂等工具 | 无 | 低 |

### P1 — 用户端核心增强（演示价值最高）

| 项 | 内容 | 依赖 |
|---|---|---|
| P1-1 | 用户端 UI 改造（首页/详情/选座/订单确认/支付结果/电子票/个人中心）+ 组件化 | P0-2 |
| P1-2 | 收藏与想看（含重复收藏幂等） | P0-1 |
| P1-3 | 优惠券（领取/下单选用/金额计算/取消退回/过期） | P0-1、下单接口扩展 |
| P1-4 | 会员等级 + 积分（升级、获取、抵扣、过期、退款扣回） | P0-1、支付成功钩子 |
| P1-5 | 消息中心（支付/出票/退票/取消/开场/券到期推送、未读数、全部已读） | P0-1 |
| P1-6 | 评价增强（星级/图片/点赞/回复/举报/审核、评分分布、发评奖励） | P0-1 |

### P2 — 管理端与运营能力

| 项 | 内容 | 依赖 |
|---|---|---|
| P2-1 | 管理端 UI 改造（侧边栏 + 顶栏 + 面包屑 + 高密度表格）、数据看板图表 | P0-2、P0-3 |
| P2-2 | 电影/排片/订单/座位/用户管理页（搜索筛选排序列设置导出批量） | P2-1 |
| P2-3 | 退票规则分档与手续费、退票审核自动释放座位 | P0-1 |
| P2-4 | 改签（差价、座位冲突、次数限制、记录） | P0-1 |
| P2-5 | 日历批量排片、场次复制、时间冲突检测 | P0-1 |
| P2-6 | 日志查询审计、统计与 Excel 导出 | P0-3、P0-4 |

### P3 — 工程化、性能与安全（答辩加分项，可裁剪）

| 项 | 内容 | 依赖 |
|---|---|---|
| P3-1 | Redis 缓存（首页/电影/影院/公告/轮播）、缓存三兄弟防护、失效策略 | P0-4 |
| P3-2 | 异步线程池（积分/消息/电子票）、定时任务扩展、任务执行状态记录 | P1-4、P1-5 |
| P3-3 | 图形/滑块验证码、登录失败锁定、接口限流、幂等控制 | P0-4 |
| P3-4 | 路由懒加载、图片压缩与静态资源缓存、日志格式统一、部署配置 | P1-1 |

> **裁剪建议**：若时间有限，P3-1 可降级为「Spring Cache + Caffeine 本地缓存 + 预留 Redis 配置」，避免引入新的中间件部署负担；P3-3 的滑块验证码可降级为图形验证码。

---

## 4. 八批次实施计划（严格对齐你的八步顺序）

每批次统一节奏：**先输出设计方案 → 再输出代码 → 等待确认 → 进入下一批**。

| 批次 | 对应步骤 | 主要产出 | 优先级 | 可演示闭环 |
|---|---|---|---|---|
| M0 | 第一步 | 本文档：清单、优先级、DB 增量设计、页面改造方案 | P0 | — |
| M1 | 第二步 | `V2__feature_enhancement.sql` + 测试数据 + 执行验证 | P0 | DB 层 10 新表 + 扩展字段可查 |
| M2 | 第三步 | 用户端 UI 改造方案（设计令牌、组件清单、7 个页面改造稿） | P0/P1 | 方案评审 |
| M3 | 第四步 | 管理端 UI 改造方案（布局、看板、7 类管理页） | P2 | 方案评审 |
| M4 | 第五步 | 收藏/优惠券/会员积分/消息/评价：后端 + 前端代码 | P1 | 领券 → 下单抵扣 → 支付得积分 → 收站内信 → 评价 |
| M5 | 第六步 | 退票规则/改签/批量排片/操作日志/导出/权限控制代码 | P0/P2 | 排片冲突检测 → 改签补差 → 退票扣手续费 |
| M6 | 第七步 | 缓存/异步/定时/限流/性能/部署配置 | P3 | 缓存命中率、限流拦截、异步任务状态 |
| M7 | 第八步 | 10 类测试用例、接口文档、更新日志、部署说明 | 全部 | 全量回归报告 |

**当前进度：M0 + M1 完成，等待确认后进入 M2。**

---

## 5. 数据库增量设计（M1 已落地）

### 5.1 脚本位置与幂等策略

- 脚本：`movie-ticket-backend/src/main/resources/db/V2__feature_enhancement.sql`
- 命名对齐 Flyway 风格 `V2__*.sql`，但**不引入 Flyway 依赖**（避免改动 `pom.xml` 与启动流程），由运维按需执行。
- 幂等三件套：
  1. 新表全部 `CREATE TABLE IF NOT EXISTS`；
  2. 加列走存储过程 `sp_add_column_if_absent`（查 `information_schema.COLUMNS` 后动态 `PREPARE`），绕开 MySQL 8 不支持 `ADD COLUMN IF NOT EXISTS` 的限制；
  3. 加索引走 `sp_add_index_if_absent`（查 `information_schema.STATISTICS`）；
  4. 初始化数据用 `INSERT ... ON DUPLICATE KEY UPDATE` 或带 `NOT EXISTS` 的 `INSERT ... SELECT`。
- 脚本可**重复执行**，执行完自动 `DROP PROCEDURE` 清理辅助存储过程。

### 5.2 索引设计要点

| 场景 | 索引 |
|---|---|
| 收藏/想看幂等 | `uk_user_movie (user_id, movie_id)` 唯一键，取消收藏置 `deleted=1`、重新收藏置回 0 |
| 领券并发防超发 | `user_coupon.uk_coupon_no` + `coupon.received_count` 条件更新（`UPDATE ... SET received_count=received_count+1 WHERE received_count < total_count`） |
| 积分并发 | `user_point.version` 乐观锁 + `point_record.idx_user_time` |
| 订单/优惠券核对 | `orders.idx_coupon_id`、`user_coupon.idx_order_no` |
| 统计按时间范围 | `orders.idx_create_time`、`payment_record.idx_pay_time`、`refund_record.idx_audit_time` |
| 规则匹配 | `refund_rule.idx_scope (scope_type, scope_id, status)`、`idx_status_priority` |
| 改签追溯 | `schedule_change.idx_order_no`、`uk_change_no` |
| 评价点赞去重 | `review_like.uk_review_user_type (review_id, user_id, like_type)` |

### 5.3 初始化数据（V2 内含）

- `member_level`：普通 / 银卡 / 金卡 / 钻石 4 级（折扣、积分倍率、退票手续费减免、优先购票权益）
- `coupon`：5 张（满减、折扣、代金、限时、指定电影）
- `user_coupon`：给 `zhangsan` / `lisi` 各发券，含已使用、已过期、未使用三种状态
- `refund_rule`：全局 4 档（开场前 >24h / 2~24h / 0.5~2h / <0.5h，手续费递增）
- `user_point` + `point_record`：为现有 5 个正常用户建积分账户与流水
- `sys_message`：补支付成功、出票、券到期、即将开场等类型消息
- `sys_permission`：从 id=100 起追加新模块权限（不与现有 1–26 冲突）
- `sys_role`：追加 `OPERATOR`（运营）、`FINANCE`（财务）并分配权限
- `sys_config`：追加锁座时长、限购数量、积分比例、验证码开关、限流阈值等键
- `movie` / `sys_user` / `movie_review`：回填标签、评分人数、会员等级、头像等示例值

---

## 6. 页面改造方案（M2/M3 的设计输入）

### 6.1 视觉规范（设计令牌）

| 令牌 | 值 | 用途 |
|---|---|---|
| `--color-bg` | `#0f1220` 深蓝紫 | 用户端页面底色 |
| `--color-surface` | `#1a1e33` | 卡片/弹窗表面 |
| `--color-primary` | `#e50914` 电影红 | 主按钮、购票、选中态 |
| `--color-accent` | `#f5c518` 金 | 评分、会员、徽章 |
| `--color-text` / `--color-muted` | `#f2f4ff` / `#8b91ad` | 主/次要文字 |
| `--radius` | 8 / 12 / 20px | 按钮 / 卡片 / 大容器 |
| `--shadow` | `0 8px 32px rgba(0,0,0,.35)` | 卡片浮起 |
| `--max-width` | 1200px（管理端 1280px） | 内容区 |
| 断点 | 1200 / 992 / 768 / 576px | 桌面 / 小桌面 / 平板 / 手机 |

管理端：浅色专业风（`#f5f7fb` 底 + 白色卡片 + 深蓝主色 `#2b3a67`），侧边栏 + 顶栏 + 内容区；移动端侧边栏折叠为抽屉，表格横向滚动。

### 6.2 公共组件（组件化清单）

`MovieCard`、`RatingStars`、`SeatMap`、`OrderStatusTag`、`EmptyState`、`PageTable`、`ImageUpload`、`DateTimeRangePicker`、`CouponSelector`、`MessageBell`、`PointBadge`、`StatCard`、`ChartWrapper`、`LoadingSkeleton`、`ConfirmDialog`（危险操作二次确认）。

### 6.3 用户端页面改造

| 页面 | 改造要点 |
|---|---|
| 首页 | 轮播图（`banner`）、热门/即将上映/高分电影、分类筛选、影院推荐、公告通知；海报懒加载 + 默认占位图 |
| 电影详情 | 海报背景虚化、剧情/演职/评分分布/好评率、收藏与想看状态、预告片、场次入口、分页评论（含图片/点赞/回复/举报） |
| 场次选择 | 日期切换、影院/电影/时间筛选、价格排序、语言版本与场次类型标签 |
| 选座 | 屏幕方向、图例、缩放/拖拽、排号列号悬浮、区域选择、已选座位与合计、剩余支付时间、订单确认栏 |
| 订单确认 | 电影/影院/影厅/场次/座位/原始金额/优惠券/会员折扣/积分抵扣/支付方式/用户信息 |
| 支付结果 | 成功动画、订单号、电子票入口、继续购票、查看订单 |
| 我的订单 | 状态筛选/搜索/取消/支付/退票/改签/电子票/评价 |
| 电子票 | 二维码、核销码、座位、开场时间、退票规则 |
| 个人中心 | 头像、手机号脱敏、订单统计、会员等级/成长值/积分、收藏与想看、券包、消息中心、修改密码 |
| 移动端 | 底部导航栏（首页/场次/订单/我的） |

### 6.4 管理端页面改造

看板（核心指标卡 + 销售趋势 + 电影/影院票房排行 + 订单状态分布 + 用户增长，支持今日/7天/30天/自定义），电影/排片/订单/退票/用户/座位/评价/优惠券/会员/消息/日志/统计 12 类管理页；统一 `PageTable`（搜索、筛选、排序、分页、列显示、导出、批量、状态标签）；表单分组布局 + 必填/长度/异步校验 + 图片上传预览；危险操作二次确认并写 `operation_log`。

### 6.5 交互与状态管理

- 路由过渡动画 + 骨架屏；按钮 loading 防重复提交；前端校验 + 后端二次校验。
- 空数据 / 网络错误 / 权限不足 / 超时 / 登录失效统一提示组件；图片失败占位；长文本省略与展开。
- Pinia 扩展：用户信息、Token、待支付订单（含倒计时恢复）、消息未读数、主题配置；刷新后恢复。
- 选座倒计时与「支付返回状态」自动轮询能力**沿用现有 `OrderDetail.vue` 实现，不重写**。

---

## 7. 兼容性与风险控制

| 风险 | 控制措施 |
|---|---|
| 破坏原接口 | 新增接口挂 `/api`、`/admin`；不兼容的大版本才用 `/api/v2`；旧字段只增不删 |
| 破坏订单状态枚举 | `orders.order_status` 1–5 与 `pay_status` 0–3 保持原义，新状态用独立字段承载 |
| 破坏支付宝沙箱链路 | 支付成功钩子以**事件/异步方式**追加积分与消息，不改 `PaymentServiceImpl#handleCallback` 主流程 |
| 物理外键 | 全部逻辑外键，仅建索引 |
| 并发超卖/超发 | 沿用 `schedule_seat.version` CAS；领券用条件更新；积分用乐观锁；关键写操作幂等键 |
| 缓存引入故障 | P3 阶段可降级为 Caffeine 本地缓存，Redis 配置默认关闭 |
| 大表统计全表扫描 | 统计走时间范围索引 + 分页上限（默认 20、上限 100），必要时引入汇总表 |
| 已有数据被覆盖 | V2 只 `ADD COLUMN` / `INSERT ... ON DUPLICATE KEY UPDATE`，无 `DROP`、无 `UPDATE` 清空语义 |

---

## 8. 测试与验收口径

对应你列出的 10 类场景，每类用例统一含：用例编号 / 功能模块 / 测试场景 / 前置条件 / 操作步骤 / 预期结果 / 实际结果 / 是否通过。M7 交付完整用例表与接口文档，M4–M6 每批随代码附**本批测试说明**。

验收基线（每批都要跑）：
1. `mvn -B test` 全绿；2. `npm run build` 成功；3. 后端 8080 与 Nginx 80 健康检查 200；4. 原有下单→支付→出票→退票闭环回归 PASS；5. 支付宝沙箱 `config` 仍为 `ALIPAY_SANDBOX`、`query` 状态字段不丢失。

---

## 9. 待你确认的事项

1. **是否按 M2 → M7 顺序继续**，且每批「方案 → 代码 → 确认」推进？
2. **复用策略是否认可**：`message` 复用 `sys_message`、`operation_log` 复用已有表，不新建同名表（否则会出现两套消息/日志数据）。
3. **P3 缓存选型**：引入 Redis（需新增部署与配置）还是先用 Caffeine 本地缓存并预留 Redis 配置？
4. **角色细分**：追加 `OPERATOR` / `FINANCE` 两个角色是否符合预期，是否需要更多角色？
5. **验证码**：图形验证码（自实现，零依赖）还是滑块验证码（需前端组件）？
