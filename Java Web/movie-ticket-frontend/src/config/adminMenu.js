/**
 * 管理端菜单配置（M3）
 *
 * ready: false 表示后端接口尚未提供，菜单显示为「规划中」并禁用，
 *        避免点击进 404；对应批次见 batch 字段。
 * permission: 权限标识，对齐 V2 增量 SQL 初始化的 sys_permission 表。
 * roles: 允许访问的角色白名单，空数组表示不限制。
 */
export const ADMIN_MENU = [
  {
    group: '概览',
    items: [
      { path: '/admin/dashboard', title: '数据看板', icon: 'DataAnalysis', permission: 'dashboard:view', roles: [], ready: true, batch: 'M3' }
    ]
  },
  {
    group: '用户与会员',
    items: [
      { path: '/admin/users', title: '用户管理', icon: 'User', permission: 'user:list', roles: [], ready: true, batch: 'M3' },
      { path: '/admin/members', title: '会员与积分', icon: 'Medal', permission: 'member:list', roles: [], ready: true, batch: 'B1' }
    ]
  },
  {
    group: '内容与排片',
    items: [
      { path: '/admin/movies', title: '电影管理', icon: 'Film', permission: 'movie:list', roles: [], ready: true, batch: 'A1' },
      { path: '/admin/cinemas', title: '影院影厅', icon: 'OfficeBuilding', permission: 'cinema:list', roles: [], ready: true, batch: 'A2' },
      { path: '/admin/schedules', title: '排片管理', icon: 'Calendar', permission: 'schedule:list', roles: [], ready: true, batch: 'M6' },
      { path: '/admin/seats', title: '座位管理', icon: 'Grid', permission: 'seat:list', roles: [], ready: true, batch: 'A3' }
    ]
  },
  {
    group: '交易',
    items: [
      { path: '/admin/orders', title: '订单管理', icon: 'Tickets', permission: 'order:list', roles: [], ready: true, batch: 'M6' },
      { path: '/admin/refunds', title: '退票审核', icon: 'RefreshLeft', permission: 'refund:audit', roles: [], ready: true, batch: 'M6' },
      { path: '/admin/changes', title: '改签记录', icon: 'Sort', permission: 'change:list', roles: [], ready: true, batch: 'V2' }
    ]
  },
  {
    group: '营销与内容审核',
    items: [
      { path: '/admin/coupons', title: '优惠券活动', icon: 'Discount', permission: 'coupon:list', roles: [], ready: true, batch: 'M5' },
      { path: '/admin/messages', title: '消息通知', icon: 'Bell', permission: 'message:list', roles: [], ready: true, batch: 'B2' },
      { path: '/admin/reviews', title: '评价审核', icon: 'ChatDotRound', permission: 'review:audit', roles: [], ready: true, batch: 'B3' }
    ]
  },
  {
    group: '系统',
    items: [
      { path: '/admin/statistics', title: '统计与导出', icon: 'TrendCharts', permission: 'statistics:view', roles: ['ADMIN', 'FINANCE'], ready: true, batch: 'OPS' },
      { path: '/admin/logs', title: '操作日志', icon: 'Document', permission: 'log:list', roles: ['ADMIN'], ready: true, batch: 'OPS' },
      { path: '/admin/settings', title: '权限与配置', icon: 'Setting', permission: 'config:list', roles: ['ADMIN'], ready: true, batch: 'OPS' }
    ]
  }
]

/** 按角色过滤菜单；roles 为空或未取到角色时放行，保证现有 ADMIN 账号不受影响 */
export function filterMenuByRoles(menu, roles = []) {
  return menu
    .map(group => ({
      ...group,
      items: group.items.filter(item => !item.roles?.length || roles.length === 0 || item.roles.some(r => roles.includes(r)))
    }))
    .filter(group => group.items.length)
}

/** 供面包屑使用的路径 → 标题映射 */
export const ADMIN_TITLE_MAP = ADMIN_MENU.reduce((map, group) => {
  group.items.forEach(item => { map[item.path] = item.title })
  return map
}, {})
