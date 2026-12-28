# 管理端 UI 改造方案（M3）

> 对应八步计划的**第四步：输出管理端 UI 改造方案，包括数据看板、电影、排片、订单、退票、用户和统计**。
> 本批次定位：**设计方案 + 布局基座 + 公共组件 + 看板样板页 + 一个表格页迁移示范**。
> 纯前端改造，**不改动任何后端接口、不改动数据库、不改动现有接口路径与统一响应结构**。

---

## 1. 现状盘点（对齐真实代码）

| 项 | 现状 | 差距 |
|---|---|---|
| 布局 | `AdminLayout.vue` 是 `page-container` 内「左栏 200px + 内容区」，无顶栏、无面包屑、无折叠 | 未达到「侧边栏 + 顶栏 + 内容区」要求；且被 `App.vue` 的用户端 header/footer/移动底栏包裹，管理端出现两套导航 |
| 主题 | `tokens.css` 已定义 `body[data-theme='admin']` 浅色专业风，`store/app.js` 已按路由自动同步主题 | 管理端专用 CSS 细节（侧栏配色、高密度表格、卡片阴影）尚未落地 |
| 菜单 | 硬编码 4 个 `el-menu-item`，无分组、无图标语义、无权限标识、无折叠 | 需求要求动态路由、权限标识、图标、折叠、面包屑 |
| 看板 | `Dashboard.vue` 四张指标卡 + 一张折线柱混图，全部**写死示例数据**，页面自带「示例数据」黄色警告条 | 需求要求核心指标、销售趋势、电影/影院票房排行、订单状态分布、用户增长趋势、时间范围切换、刷新、空数据提示 |
| 表格页 | `AdminUsers` / `AdminOrders` / `Refunds` 三个页面各自手写 toolbar + `el-table` + `el-pagination` | 重复代码多；缺排序、列显示、导出、批量操作、状态标签统一、危险操作二次确认规范 |
| 后端接口 | 仅 4 个：`/api/admin/orders`、`/api/admin/users`、`/api/admin/users/{id}/status`、`/api/admin/refunds`、`/api/admin/refunds/{id}/audit` | 电影/排片/座位/优惠券等管理接口尚未存在，属 M5/M6 范围 |
| 分页上限 | `PageQuery.pageSize` `@Max(100)`，实测订单 19 / 用户 6 / 退款 4 | 数据量小，前端聚合可行；必须设聚合上限防止全表拉取 |
| 权限 | `JwtInterceptor` 对 `/api/admin/**` 强制 ADMIN；`store/user.js` 只有 `isAdmin` | 需求中的 OPERATOR/FINANCE 细分属 M6，本批次只预留权限标识与过滤能力 |

**关键结论**：本批次**不伪造任何后端接口**。看板全部指标用现有 3 个分页接口在前端聚合得到真实数据；需要专门统计 SQL 才能精确的部分（上座率、退票率、支付方式占比）在方案中标注 M7 接入点，页面上以「暂无数据/待接入」诚实呈现，不编造数字。

---

## 2. 设计目标与原则

1. **渐进迁移**：不逐页硬改业务参数，先搭壳体与基座，已有页面按批次迁移；M3 只迁移 `AdminUsers` 作示范，其余三页逻辑完全不动。
2. **独立 Shell**：管理端路由走独立布局分支，彻底去掉用户端 header/footer/移动底栏；`data-theme=admin` 由 `store/app.js` 继续按路由同步。
3. **零后端改动**：所有能力由现有接口 + 前端组件实现；接口路径、统一响应 `{code,message,data}`、分页 `{records,total,pageNum,pageSize}` 保持不变。
4. **权限标识先行**：菜单配置带 `roles` / `permission` 字段并做前端过滤；后端仍以 `SecurityUtils.requireAdmin()` 兜底，前端过滤只做展示，不替代后端校验。
5. **诚实数据**：没有数据的图表显示空状态，不填造数字；「规划中」菜单项明确禁用并标注所属批次，不产生 404 路由。

---

## 3. 布局规范

```
┌──────────────────────────────────────────────────────────┐
│ 侧边栏 220px（折叠 64px）        │ 顶栏 60px               │
│  · 品牌区（烧冻鸡翅 / 管理后台）      │  折叠按钮 · 面包屑 · 刷新 │
│  · 分组菜单（图标 + 权限标识）    │  返回前台 · 管理员下拉    │
│  · 底部折叠开关 / 版本信息       ├──────────────────────────┤
│                                 │ 内容区（最大 1280px）     │
│                                 │  页面头（标题/描述/操作区）│
│                                 │  指标卡 / 图表 / 高密度表 │
└──────────────────────────────────────────────────────────┘
```

| 项 | 规范 |
|---|---|
| 侧边栏 | 展开 220px / 折叠 64px，`el-menu` 支持分组标题、图标、`collapse-transition`；深色 `#1e2749` 底 + 浅色文字，与用户端深色主题区分 |
| 顶栏 | 60px，白底；左：折叠按钮 + 面包屑（由 `route.matched` 生成）；右：刷新当前页、返回前台、管理员头像下拉（个人中心/退出登录） |
| 内容区 | 背景 `--admin-bg`，最大宽度 `--layout-width-admin: 1280px`，内边距 24px，`ui-fade` 过渡动画 |
| 响应式 | ≥1200 全展开；768–1200 侧栏自动折叠为图标；<768 侧栏变抽屉（遮罩关闭），内容区横向滚动由 `AdminTable` 内部承担 |
| 主题 | 复用 `tokens.css` 的 `--admin-*` 与 `body[data-theme='admin']` 的 `--el-*` 映射，新增 `styles/admin.css` 只写管理端特有选择器 |

**App.vue 改动**：新增 `route.meta.adminLayout` 分支，为 true 时只渲染 `<router-view />`（管理端自管全屏），否则渲染原用户端 shell。改动是条件分支，用户端行为零变化。

**router 改动**：仅给 `/admin` 父路由加 `meta.adminLayout: true`；所有 path、name、children、懒加载方式、鉴权守卫**不变**。

---

## 4. 动态菜单与权限

新增 `src/config/adminMenu.js`，配置结构：

```js
{
  group: '概览',
  items: [
    { path: '/admin/dashboard', title: '数据看板', icon: 'DataAnalysis',
      permission: 'dashboard:view', roles: ['ADMIN', 'OPERATOR', 'FINANCE'], ready: true }
  ]
}
```

| 字段 | 说明 |
|---|---|
| `permission` | 权限标识，对齐 V2 已初始化的 `sys_permission` 表（27 条），供 M6 动态路由使用 |
| `roles` | 允许访问的角色白名单；当前 `store/user.js` 只有 ADMIN，过滤函数 `hasMenuAccess()` 对空 roles 视为放行，保证现有账号不受影响 |
| `ready` | `false` 表示后端接口尚未提供，菜单显示为「规划中」且禁用，附目标批次；避免点击进 404 |
| `icon` | Element Plus 图标组件名字符串，与 `App.vue` 底栏同样用 `<component :is>` 动态渲染 |

**菜单分组与 12 类管理页清单**（`✓` = 本批次已有路由，`○` = 规划中禁用）：

| 分组 | 页面 | 状态 | 目标批次 |
|---|---|---|---|
| 概览 | 数据看板 | ✓ 本批次重写 | M3 |
| 用户与会员 | 用户管理 | ✓ 本批次迁移示范 | M3 |
| 用户与会员 | 会员等级 / 积分流水 | ○ | M5 |
| 内容与排片 | 电影管理 | ○ | M5 |
| 内容与排片 | 影院影厅 | ○ | M6 |
| 内容与排片 | 排片管理（日历/批量） | ○ | M6 |
| 内容与排片 | 座位管理 | ○ | M6 |
| 交易 | 订单管理 | ✓ 保持原逻辑 | M6 迁移 |
| 交易 | 退票审核 | ✓ 保持原逻辑 | M6 迁移 |
| 交易 | 改签记录 | ○ | M6 |
| 营销 | 优惠券 / 活动 | ○ | M5 |
| 营销 | 消息通知 / 评价审核 | ○ | M5 |
| 系统 | 数据统计与导出 | ○ | M7 |
| 系统 | 操作日志 | ○ | M6 |
| 系统 | 系统配置 / 权限 | ○ | M6 |

面包屑由 `route.matched` 的 `meta.title` 拼接，无需额外配置。

---

## 5. 高密度表格规范（公共基座 `AdminTable.vue`）

能力矩阵（本批次实现 / 预留）：

| 能力 | 本批次 | 说明 |
|---|---|---|
| 加载态 / 空数据 / 错误提示 | ✓ | `v-loading` + `EmptyState`，错误由 Axios 拦截器统一弹出 |
| 搜索 / 筛选区 | ✓ | `toolbar` 插槽，页面自带 |
| 分页（10/20/50/100） | ✓ | `v-model:pageNum/pageSize`，遵守后端 `@Max(100)` |
| 排序 | ✓ | `sortable` 透传，本批次为前端排序（后端排序字段待 M7） |
| 列显示设置 | ✓ | `el-dropdown` + `checkbox`，列可见性存 localStorage |
| 导出 CSV | ✓ | 前端基于当前结果集导出 UTF-8 BOM CSV，不依赖后端；M7 换 Excel 接口 |
| 批量操作 | 预留 | `selectable` + `selection-change` 事件已透传，M6 接批量接口 |
| 状态标签统一 | ✓ | 复用 M2 的 `OrderStatusTag`、`format.js` |
| 危险操作二次确认 | ✓ | `ElMessageBox.confirm` 规范，写在页面层 |
| 移动端横向滚动 | ✓ | 表格容器 `overflow-x:auto`，侧栏折叠不挤压 |

`AdminTable` 通过 `columns` 配置数组 + 默认插槽提供自定义列渲染，页面不再重复写 `el-table` / `el-pagination` 样板。

---

## 6. 表单规范（供 M5/M6 使用，本批次定标准）

- 分组布局：`el-divider` + 分组小标题，栅格 `el-row :gutter="16"`，标签宽度统一 100px。
- 校验：前端 `el-form :rules`（必填 / 长度 / 格式 / 范围）+ 后端 `@Valid` 再次校验；提交按钮 `loading` 防重复提交。
- 字数限制：`maxlength` + `show-word-limit`；金额用 `el-input-number :precision="2" :min="0"`。
- 图片上传：M5 落地 `ImageUpload` 组件（预览、删除、类型/大小校验、压缩）；本批次 `AppImage` 已提供占位降级。
- 成功/失败反馈：`ElMessage`，异常由 Axios 拦截器统一处理，页面 `catch` 不再重复弹窗。

---

## 7. 数据看板设计（`Dashboard.vue` 重写）

**数据来源（全部真实）**：`utils/adminStats.js` 并发调用
`getAdminOrders({pageNum,pageSize:100})` → 分页拉全量（上限 20 页 / 2000 条，防止失控）、
`getAdminUsers({pageNum,pageSize:100})`、
`getAdminRefunds({pageNum,pageSize:100})`，在前端按 `createTime` / `payTime` 聚合。

| 区块 | 计算口径 | 图表 |
|---|---|---|
| 核心指标卡 ×4 | 订单总数、支付金额（已支付/已完成订单 `payAmount` 求和）、退票金额（审核通过退款 `amount` 求和）、新增用户数 | `StatCard`，附环比箭头（对比上一等长周期） |
| 销售趋势 | 按日分组的支付金额 + 订单数 | `ChartCard` 折线 + 柱混图（ECharts） |
| 订单状态分布 | `orderStatus` 分组计数 | 环形饼图 |
| 电影票房排行 | 按 `movieName` 汇总 `payAmount` Top 8 | 横向条形图 |
| 影院票房排行 | 按 `cinemaName` 汇总 `payAmount` Top 8 | 横向条形图 |
| 用户增长趋势 | 按 `createTime` 日期分组累计新用户 | 面积折线图 |

**交互**：时间范围切换（今日 / 近 7 天 / 近 30 天 / 全部）、手动刷新、加载骨架、空数据提示、`ChartCard` 统一处理 `resize` / `dispose` / 窗口卸载，避免内存泄漏。

**M7 接入点（本批次不做假数据）**：上座率、退票率、支付方式占比、精确票房汇总 SQL、Excel 导出接口。这些需要 `V2` 之后的统计接口或汇总表，页面预留位置并标注「待 M7 统计接口接入」，不在本批次编造数值。

---

## 8. 公共组件清单

| 组件 | 归属 | 作用 |
|---|---|---|
| `AdminPageHeader.vue` | M3 新增 | 标题 + 描述 + 右侧操作区 + 可选面包屑补充 |
| `AdminTable.vue` | M3 新增 | 高密度分页表格基座（列设置 / 排序 / CSV 导出 / 空态） |
| `StatCard.vue` | M3 新增 | 指标卡（数值、单位、图标、趋势、加载骨架） |
| `ChartCard.vue` | M3 新增 | ECharts 封装（option 传入、resize、dispose、空数据） |
| `AppImage` / `EmptyState` / `OrderStatusTag` / `LoadingSkeleton` / `RatingStars` / `MovieCard` | M2 已有 | 复用 |
| `ImageUpload` / `CouponSelector` / `SeatMap` / `TimeRangePicker` | M5/M6 | 方案占位 |

目录规范：`src/components/admin/` 放管理端专用组件，`src/components/` 放通用组件；文件名 PascalCase，`<script setup>` + `defineProps` / `defineEmits`。

---

## 9. 交互与异常规范

- 路由切换 `ui-fade` 过渡；所有写操作按钮 `loading` 防重复提交。
- 表格加载态、空数据、网络错误（Axios 拦截器）、403 无权限、401 登录失效、超时 15s 均有统一表现。
- 危险操作（禁用账号、退票审核、批量删除）一律 `ElMessageBox.confirm` 二次确认，M6 由 `OperationLogAspect` 记录审计日志。
- 金额用 `format.amount()`、时间用 `format.dateTime()`、状态用 `format.orderStatusText()`，管理端不再各页自写映射。
- 刷新页面：Pinia `store/user.js` 从 localStorage 恢复 token，`router.beforeEach` 在 `requiresAdmin` 时 `fetchProfile()` 补 roles，管理端直接访问 URL 可正常鉴权。

---

## 10. 兼容性与风险

| 风险 | 应对 |
|---|---|
| `App.vue` 分支影响用户端 | 条件分支默认走原 shell；仅 `/admin` 加 `adminLayout` meta，用户端 DOM 不变 |
| 主题串色 | `data-theme` 由 `store/app.js` 按路由同步，watch 已有 `immediate: true`；`admin.css` 全部限定在 `.admin-*` 前缀或 `body[data-theme='admin']` 下 |
| ECharts 内存泄漏 | `ChartCard` 统一 `onBeforeUnmount` 调 `dispose()` 并移除 resize 监听 |
| 前端聚合性能 | 分页上限 100、最大 20 页、3 接口并发、`Promise.all` + 局部 try/catch；数据量大时由 M7 统计接口接管 |
| 列显示设置持久化 | localStorage key 带页面标识，读失败时回退默认列 |
| CSV 导出中文乱码 | 写 UTF-8 BOM (`\ufeff`)，字段做引号转义 |
| 菜单权限误伤现有账号 | `roles` 为空时视为放行；`ready:false` 只禁用不隐藏，不新增路由 |

---

## 11. 验收口径（M3 本级）

| 编号 | 场景 | 预期 |
|---|---|---|
| M3-01 | `npm run build` | 通过，无新增 error |
| M3-02 | 管理员登录 → `/admin/dashboard` | 只出现管理端侧栏 + 顶栏；无用户端 header/footer/移动底栏 |
| M3-03 | 侧栏折叠 / 展开 | 220px ↔ 64px，菜单图标与文字正确切换，刷新后保持 |
| M3-04 | 面包屑 / 返回前台 | 面包屑显示「管理后台 / 数据统计」，返回前台跳首页且主题切回深色 |
| M3-05 | 看板指标 | 数值与 `/api/admin/orders`、`/api/admin/users`、`/api/admin/refunds` 实际数据一致（非写死） |
| M3-06 | 时间范围切换 / 刷新 | 图表与指标随范围重算，刷新按钮重新拉数 |
| M3-07 | 空数据 | 范围过滤无结果时图表显示空状态而非报错或 NaN |
| M3-08 | `AdminUsers` 迁移 | 搜索、状态筛选、分页、启用/禁用、二次确认行为与原页面一致 |
| M3-09 | 列显示 / CSV 导出 | 勾选生效并持久化；导出文件含 BOM、列名与行数正确 |
| M3-10 | 回归 | 用户端首页/订单页、支付宝 config、`mvn -B test`、Nginx 80 与 8080 健康检查均正常 |
| M3-11 | 无权限访问 | 普通用户访问 `/admin` 由路由守卫拦截并提示「无权限访问管理后台」 |

---

## 12. 后续批次映射

- **M4**：用户端其余页面（电影详情、选座、订单、电子票、个人中心）按 M2 基座迁移。
- **M5**：收藏/优惠券/会员积分/消息/评价增强 → 新增后端接口 + 前端页面 + 权限 + 测试。
- **M6**：退票规则、改签、批量排片、操作日志、导出、动态权限（`OPERATOR`/`FINANCE`）→ 管理端表格页按 `AdminTable` 规范迁移。
- **M7**：Redis 缓存、异步任务、定时任务、验证码限流、统计接口与 Excel 导出、部署配置；看板切到统计接口。

> 本批次为**纯前端 UI 基座改造，无新增业务功能**，因此不产生新增后端接口与数据库变更 SQL；M5/M6 的业务功能批次会逐项满足「后端接口 + 增量 SQL + 前端页面 + 权限控制 + 异常处理 + 测试说明」的交付要求。
