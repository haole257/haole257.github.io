# 第三步：用户端 UI 改造方案（M2）

> 对应总计划 M2 批次 / 优先级 P0-2 + P1-1
> 基线：Vue 3 + Vite + Element Plus + Pinia，现有 12 个用户端页面、1 个公共组件 `QrCode.vue`
> 原则：**不动后端接口、不动请求参数与响应结构、不动任何业务判断逻辑**；本批只做设计令牌、全局样式适配、公共组件、Pinia/工具扩展，并以首页作为第一个改造样板

---

## 1. 改造边界与本批落地范围

| 层次 | 本批落地 | 后续批次 |
|---|---|---|
| 设计令牌 + 全局样式 | ✅ `styles/tokens.css`、`styles/index.css` 扩展 | — |
| Element Plus 深色适配 | ✅ 用 CSS 变量覆盖，管理端保持浅色 | — |
| 公共组件 | ✅ `AppImage`、`MovieCard`、`RatingStars`、`EmptyState`、`OrderStatusTag`、`LoadingSkeleton` | `SeatMap`、`PageTable`、`CouponSelector` 等随各模块落地 |
| 状态管理 / 工具 | ✅ `store/app.js`、`utils/format.js` | 消息未读数接后端接口在 M4 |
| 页面 | ✅ 首页 `Home.vue` | 电影详情/选座/订单/电子票/个人中心在 M4、M5 随业务模块改造 |
| 路由与布局 | ✅ 路由过渡动画、移动端底部导航 | 动态菜单在 M3/M5 |

**渐进迁移策略**：用户端启用深色影院主题（`body[data-theme="cinema"]`），管理端保持浅色专业风（`data-theme="admin"`）。深色通过覆盖 Element Plus 的 `--el-*` CSS 变量实现，现有页面的 Element Plus 组件自动适配，无需逐页重写；自定义类在 `index.css` 中集中覆盖。这样**一次切换全站统一**，又避免逐页硬改造成大面积回归。

---

## 2. 视觉规范（设计令牌）

### 2.1 用户端：深色影院感

| 分类 | 令牌 | 值 |
|---|---|---|
| 背景 | `--ui-bg` / `--ui-surface` / `--ui-surface-2` | `#0f1220` / `#1a1e33` / `#232945` |
| 主色 | `--ui-primary` / `--ui-primary-dark` | `#e50914` 电影红 / `#b20710` |
| 点缀 | `--ui-accent` | `#f5c518` 金（评分、会员、徽章） |
| 文字 | `--ui-text` / `--ui-muted` / `--ui-dim` | `#f2f4ff` / `#a9b0cc` / `#757d9c` |
| 边框 | `--ui-border` | `#2c3350` |
| 语义 | `--ui-success` / `--ui-warning` / `--ui-danger` / `--ui-info` | `#21c07a` / `#f5a524` / `#ef4444` / `#5b8def` |
| 圆角 | `--radius-sm/md/lg/xl` | `8 / 12 / 20 / 999` px |
| 阴影 | `--shadow-card` / `--shadow-hover` | `0 8px 32px rgba(0,0,0,.35)` / `0 16px 40px rgba(229,9,20,.18)` |
| 间距 | `--space-1..6` | `4 / 8 / 12 / 16 / 24 / 32` px |
| 字号 | `--font-xs..3xl` | `12 / 13 / 14 / 16 / 20 / 28 / 36` px |
| 容器 | `--layout-width` / `--layout-width-admin` | `1200px` / `1280px` |
| 断点 | `--bp-*`（JS 侧同名常量） | `1200 / 992 / 768 / 576` px |

字体栈统一：`'PingFang SC','Microsoft YaHei',-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif`；数字与评分用 `font-variant-numeric: tabular-nums`。

### 2.2 管理端

浅色专业风：`#f5f7fb` 底 + `#fff` 卡片 + `#2b3a67` 深蓝主色，高密度表格（行高 44px、字号 13px），侧边栏 220px + 顶栏 60px + 内容区。M3 落地。

### 2.3 Element Plus 变量映射（深色适配核心）

```
--el-color-primary        -> --ui-primary
--el-bg-color / --el-bg-color-page / --el-bg-color-overlay -> --ui-surface / --ui-bg
--el-text-color-primary/regular/secondary/placeholder      -> --ui-text / --ui-muted / --ui-dim
--el-border-color / -light / -lighter                      -> --ui-border
--el-fill-color-blank / -light / -lighter                   -> --ui-surface / --ui-surface-2
```
覆盖后 `el-card`、`el-input`、`el-select`、`el-table`、`el-pagination`、`el-dialog`、`el-form` 等自动适配深色，无需改组件代码。

---

## 3. 目录结构与命名规范

```
src/
  styles/
    tokens.css          # 设计令牌（纯变量，无选择器副作用）
    index.css           # 全局样式、Element Plus 变量适配、工具类、过渡动画
  components/
    AppImage.vue        # 图片占位/懒加载/失败降级
    MovieCard.vue       # 电影卡片
    RatingStars.vue     # 星级评分（只读 + 可交互）
    EmptyState.vue      # 空数据/网络错误/权限不足/登录失效
    OrderStatusTag.vue  # 订单状态标签
    LoadingSkeleton.vue # 骨架屏（卡片/列表/详情）
    QrCode.vue          # 已有
  store/
    user.js             # 已有
    app.js              # 新增：主题、待支付订单、消息未读数
  utils/
    format.js           # 新增：金额/时间/状态/手机号统一格式化
  views/                # 页面，按路由懒加载（现有已懒加载）
```

命名：组件 `PascalCase`、组合式函数 `useXxx`、props `camelCase`、事件 `kebab-case`、CSS 类 `kebab-case` + `ui-` 前缀工具类。所有组件用 `<script setup>`，明确 `defineProps` / `defineEmits` / 默认值。

---

## 4. 公共组件设计

| 组件 | Props | Events | 说明 |
|---|---|---|---|
| `AppImage` | `src`、`alt`、`ratio`、`fit`、`rounded` | `error` | `loading="lazy"`，失败显示电影胶片占位图 + alt 文本；避免海量 `failedPosters` 数组逻辑散落各页 |
| `MovieCard` | `movie`、`showBuy`、`size` | `click`、`buy` | 海报、名称、评分（`RatingStars`）、类型、时长、上映日期、状态角标、购票按钮；hover 上浮 + 红边光晕 |
| `RatingStars` | `modelValue`、`max`、`readonly`、`size`、`showScore` | `update:modelValue` | 金色星标，支持半星显示与只读展示 |
| `EmptyState` | `type`（empty/error/forbidden/expired）、`title`、`description` | `retry` | 统一空数据/网络错误/权限不足/登录失效提示，可带重试按钮 |
| `OrderStatusTag` | `status`、`payStatus` | — | 1 待支付 / 2 已支付 / 3 已取消 / 4 已退票 / 5 已完成 的语义色标签 |
| `LoadingSkeleton` | `type`（card/list/detail）、`count`、`rows` | — | 首屏骨架屏，替代整页 `v-loading` 白屏 |

`SeatMap`、`PageTable`、`CouponSelector`、`ImageUpload`、`DateTimeRangePicker`、`MessageBell`、`StatCard`、`ChartWrapper`、`ConfirmDialog` 在 M3–M5 随模块落地，方案见总计划 6.2。

---

## 5. 页面改造稿

### 5.1 首页（本批落地）

区块顺序：
1. **Hero 轮播**：3–4 帧，用 `/api/movies` 的热映高分电影生成（海报虚化背景 + 标题 + 评分 + 「立即购票」），自动轮播 5s、左右箭头、指示点、暂停悬停。无 banner 接口时不编造数据，标注 M4 接 `/api/banners`。
2. **公告通知条**：静态占位文案（M4 接 `/api/notices`），可关闭、滚动展示。
3. **分类筛选 + 搜索**：分类 chips、名称搜索、上映状态、最低评分、排序（评分/热度/上映日期），**沿用现有 `MovieQuery` 参数**，只换视觉。
4. **热门电影**：`status=1 & hot=1 & sortBy=score`，网格 `MovieCard`。
5. **即将上映**：`status=0`，横向卡片带「想看」占位（M4 接 `user_wish`）。
6. **高分电影**：`minScore=9`，Top 榜样式（金色排名徽章 + `RatingStars`）。
7. **影院推荐**：`/api/cinemas` 列表，卡片展示名称、地址、电话，点击进场次页带 `cinemaId`。
8. **加载/空态**：`LoadingSkeleton` + `EmptyState`，分页上限 20。

### 5.2 电影详情页（M4）

海报背景虚化 + 毛玻璃信息卡；剧情简介（长文本展开/收起）、演职人员、语言/地区/时长/上映日期；`RatingStars` 综合评分 + 评分人数 + 评分分布条 + 好评率；收藏/想看状态按钮（M4 接口）；预告片入口（`trailer_url` 已在 V2 扩展）；场次快捷入口；分页评论（图片、点赞、回复、举报、置顶热门、发评奖励积分）。

### 5.3 选座页（M5）

屏幕方向指示条、座位图例（可选/已选/锁定/已售/维修）、`SeatMap` 支持缩放（0.8–1.6 倍）、拖拽平移、排号列号悬浮提示、按区域选择、清空选择、数量上限（取 `sys_config.order.max.seats`）；右侧订单确认栏常驻显示已选座位、单价、总价、剩余支付时间；超时自动释放并提示。

### 5.4 订单相关页（M4/M5）

- **订单确认页**：电影/影院/影厅/场次/座位/原始金额/优惠券/会员折扣/积分抵扣/支付方式/用户信息（字段已由 V2 扩展）。
- **支付结果页**：成功动画、订单号、电子票入口、继续购票、查看订单。
- **我的订单页**：状态筛选、搜索、`OrderStatusTag`、取消/支付/退票/改签/电子票/评价操作，危险操作二次确认。
- **电子票页**：二维码（复用 `QrCode.vue`）、核销码、电影/座位/开场时间、退票规则说明。

### 5.5 个人中心（M4）

头像（`AppImage`）、手机号脱敏（`format.maskPhone`）、订单统计、会员等级/成长值/积分（`format.amount`/`format.number`）、收藏与想看列表、券包、消息中心（未读角标）、修改密码。

---

## 6. 状态管理与工具

`store/app.js`（Pinia）：
- `theme`：由路由 `meta` 自动推导 `cinema` / `admin`，写入 `document.body.dataset.theme`，刷新后可恢复；
- `pendingOrder`：`{ orderNo, expireTime }`，用 `localStorage` 持久化，支持刷新后恢复支付倒计时；
- `unreadCount`：消息未读数（M4 接后端），当前为占位 0；
- `setPendingOrder` / `clearPendingOrder` / `setUnreadCount`。

`utils/format.js`：`amount`（¥ 千分位 2 位小数）、`date`/`dateTime`、`maskPhone`、`orderStatusText`/`orderStatusType`、`payStatusText`、`duration`（分钟 → `2小时8分`）、`truncate`。

> `store/user.js` **不修改**，保持原有登录态逻辑。

---

## 7. 交互与响应式规范

- **过渡动画**：`<router-view>` 外包 `<transition name="ui-fade" mode="out-in">`，200ms 淡入 + 8px 位移；卡片 hover 统一 `transform: translateY(-4px)`。
- **加载/防重**：按钮 `loading` + `disabled` 防重复提交；列表用骨架屏；表单前端必填/长度/格式校验，后端二次校验（M4 起）。
- **统一提示**：`EmptyState` 覆盖空数据、网络错误、权限不足、登录失效；Axios 拦截器已有 401/403 处理，不重复实现。
- **图片**：一律走 `AppImage`，失败显示默认占位图；`loading="lazy"`。
- **长文本**：`ui-ellipsis-1/2/3` 工具类 + 详情页「展开/收起」。
- **响应式**：`>=1200` 四列；`992–1199` 三列；`768–991` 两列；`<768` 两列紧凑 + 底部导航栏（首页/场次/订单/我的），顶栏菜单折叠为图标；`<576` 单列 Hero、隐藏次要筛选。
- **管理端**：小屏侧边栏折叠、表格横向滚动（M3）。

---

## 8. 兼容性与风险控制

| 风险 | 控制 |
|---|---|
| 深色切换导致现有页面文字不可读 | 只覆盖 Element Plus CSS 变量与 `index.css` 中少量全局类；登录后/订单/管理端逐页浏览器实测 |
| 管理端被染成深色 | `App.vue` 依据 `route.meta.requiresAdmin || route.path.startsWith('/admin')` 切 `admin` 浅色主题 |
| 改动现有页面业务逻辑 | 本批只新增文件 + 改 `Home.vue`、`App.vue`、`main.js`、`styles/index.css`；不动 `store/user.js`、`api/*`、`router/index.js` 的路由定义 |
| 轮播/公告无后端接口 | 用现有 `/api/movies` 组合生成，公告为静态占位并显式标注后续接入点，不伪造接口 |
| 分页上限 | 首页查询 `pageSize <= 20`，与后端分页上限规范一致 |
| 刷新后主题/倒计时丢失 | `store/app.js` 从 `localStorage` 恢复 |

---

## 9. 验收口径（本批）

1. `npm run build` 成功，无新增警告/错误。
2. 浏览器实测：首页轮播、热门/即将上映/高分/影院推荐/分类筛选均渲染，空态与骨架屏可用。
3. 现有页面回归：登录、电影详情、场次、选座、我的订单、个人中心、管理后台在深色/浅色主题下可读、可操作。
4. 移动端 375px 宽度下底部导航出现、无横向溢出。
5. 后端零改动，`mvn -B test` 与 8080/Nginx 健康检查保持通过；支付宝沙箱链路不回归。

---

## 10. 下一批

M3：管理端 UI 改造方案（侧边栏 + 顶栏 + 面包屑、数据看板、12 类管理页、高密度表格与表单规范）。**本批完成后等待确认再继续。**
