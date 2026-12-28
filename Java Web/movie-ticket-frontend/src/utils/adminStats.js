/**
 * 管理端看板数据聚合（M3）
 *
 * 零后端改动：全部指标由现有 3 个分页接口在前端聚合得到真实数据。
 * 后端 PageQuery.pageSize 上限 100，故分页拉全量并设 MAX_PAGES 上限防止失控；
 * M7 接入统计接口后，直接替换 fetchAllAdminData 即可，computeStats 的入参结构保持不变。
 */
import { getAdminOrders, getAdminUsers, getAdminRefunds } from '@/api/admin'
import { amount } from '@/utils/format'

const PAGE_SIZE = 100
const MAX_PAGES = 20

/** 单个接口分页拉全量；失败时返回空数组而不中断其它接口 */
async function fetchPaged(request, extra = {}) {
  const all = []
  for (let page = 1; page <= MAX_PAGES; page++) {
    let data
    try {
      data = await request({ pageNum: page, pageSize: PAGE_SIZE, ...extra })
    } catch (e) {
      return { records: all, error: e?.message || '请求失败' }
    }
    const records = data?.records || []
    all.push(...records)
    if (records.length < PAGE_SIZE || all.length >= (data?.total ?? 0)) break
  }
  return { records: all, error: null }
}

export async function fetchAllAdminData() {
  const [orders, users, refunds] = await Promise.all([
    fetchPaged(getAdminOrders),
    fetchPaged(getAdminUsers),
    fetchPaged(getAdminRefunds)
  ])
  return {
    orders: orders.records,
    users: users.records,
    refunds: refunds.records,
    errors: [orders.error && `订单：${orders.error}`, users.error && `用户：${users.error}`, refunds.error && `退款：${refunds.error}`].filter(Boolean),
    truncated: [orders, users, refunds].some(r => r.records.length >= PAGE_SIZE * MAX_PAGES)
  }
}

export const RANGE_OPTIONS = [
  { label: '今日', value: 'today' },
  { label: '近 7 天', value: '7d' },
  { label: '近 30 天', value: '30d' },
  { label: '全部', value: 'all' }
]

function startOfDay(d) {
  const x = new Date(d)
  x.setHours(0, 0, 0, 0)
  return x.getTime()
}

export function rangeBounds(range, now = Date.now()) {
  const today = startOfDay(now)
  if (range === 'today') return { start: today, end: Infinity, prevStart: today - 86400000, prevEnd: today }
  if (range === '7d') return { start: today - 6 * 86400000, end: Infinity, prevStart: today - 13 * 86400000, prevEnd: today - 6 * 86400000 }
  if (range === '30d') return { start: today - 29 * 86400000, end: Infinity, prevStart: today - 59 * 86400000, prevEnd: today - 29 * 86400000 }
  return { start: 0, end: Infinity, prevStart: 0, prevEnd: 0 }
}

function ts(v) {
  if (!v) return 0
  const t = new Date(String(v).replace(' ', 'T')).getTime()
  return Number.isFinite(t) ? t : 0
}

function inRange(t, start, end) { return t >= start && t < end }

const PAID_STATUS = new Set([2, 5])

/** 有效支付金额：已支付/已完成订单的 payAmount */
function paidAmount(o) {
  return PAID_STATUS.has(o.orderStatus) || o.payStatus === 1 ? Number(o.payAmount || 0) : 0
}

function dayKey(t) {
  const d = new Date(t)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function trendOf(records, start, end, valueFn) {
  // 「全部」范围以最早一条数据为起点，最多展示 31 个自然日
  let effectiveStart = start
  if (start === 0 && records.length) {
    const times = records.map(r => ts(r.createTime)).filter(Boolean)
    if (times.length) effectiveStart = startOfDay(Math.min(...times))
  }
  const until = Math.min(end === Infinity ? Date.now() : end, Date.now())
  const anchor = startOfDay(until)
  // 以「自然日」为粒度：today=1、7d=7、30d=30，不用 ceil 避免当天已过小时数多算一天
  const days = Math.max(1, Math.min(31, Math.floor((anchor - effectiveStart) / 86400000) + 1))
  const keys = []
  for (let i = days - 1; i >= 0; i--) keys.push(dayKey(anchor - i * 86400000))
  const totalMap = Object.fromEntries(keys.map(k => [k, { amount: 0, count: 0 }]))
  records.forEach(r => {
    const t = ts(r.createTime)
    if (!inRange(t, start, end)) return
    const k = dayKey(t)
    if (!totalMap[k]) return
    const v = valueFn(r)
    totalMap[k].amount += Number(v || 0)
    totalMap[k].count += 1
  })
  return keys.map(k => ({ label: k.slice(5), ...totalMap[k] }))
}

function rankOf(records, key, limit = 8) {
  const map = new Map()
  records.forEach(r => {
    const k = r[key] || '未知'
    map.set(k, (map.get(k) || 0) + paidAmount(r))
  })
  return [...map.entries()].map(([name, value]) => ({ name, value: Number(value.toFixed(2)) }))
    .filter(x => x.value > 0)
    .sort((a, b) => b.value - a.value)
    .slice(0, limit)
}

function percent(cur, prev) {
  if (!prev) return cur > 0 ? 100 : 0
  return ((cur - prev) / prev) * 100
}

/**
 * 聚合统计（纯函数，便于测试）
 * @returns { cards, trend, statusDist, movieRank, cinemaRank, userGrowth, hasData }
 */
export function computeStats(data, range = '7d') {
  const { orders = [], users = [], refunds = [] } = data || {}
  const { start, end, prevStart, prevEnd } = rangeBounds(range)

  const curOrders = orders.filter(o => inRange(ts(o.createTime), start, end))
  const prevOrders = orders.filter(o => inRange(ts(o.createTime), prevStart, prevEnd))
  const curUsers = users.filter(u => inRange(ts(u.createTime), start, end))
  const prevUsers = users.filter(u => inRange(ts(u.createTime), prevStart, prevEnd))
  const okRefunds = refunds.filter(r => r.refundStatus === 1)
  const curRefunds = okRefunds.filter(r => inRange(ts(r.createTime), start, end))
  const prevRefunds = okRefunds.filter(r => inRange(ts(r.createTime), prevStart, prevEnd))

  const sum = (arr, fn) => arr.reduce((s, x) => s + Number(fn(x) || 0), 0)
  const totalAmount = sum(curOrders, paidAmount)
  const prevAmount = sum(prevOrders, paidAmount)
  const refundAmount = sum(curRefunds, r => r.amount)
  const prevRefundAmount = sum(prevRefunds, r => r.amount)

  const cards = [
    { label: '订单总数', value: curOrders.length, icon: 'Tickets', color: '#2b3a67', trend: percent(curOrders.length, prevOrders.length), foot: '较上一周期' },
    { label: '支付金额', value: amount(totalAmount), icon: 'Money', color: '#e05a5a', trend: percent(totalAmount, prevAmount), foot: '较上一周期' },
    { label: '退款金额', value: amount(refundAmount), icon: 'RefreshLeft', color: '#21a06a', trend: percent(refundAmount, prevRefundAmount), foot: '审核通过的退票' },
    { label: '新增用户', value: curUsers.length, icon: 'User', color: '#d97706', trend: percent(curUsers.length, prevUsers.length), foot: '较上一周期' }
  ]

  const trend = trendOf(curOrders, start, end, paidAmount)
  const userTrend = trendOf(curUsers, start, end, () => 0)
  let cumulative = 0
  const userGrowth = userTrend.map(p => { cumulative += p.count; return { label: p.label, value: cumulative } })

  const STATUS = { 1: '待支付', 2: '已支付', 3: '已取消', 4: '已退票', 5: '已完成' }
  const statusDist = Object.entries(STATUS)
    .map(([k, name]) => ({ name, value: curOrders.filter(o => o.orderStatus === Number(k)).length }))
    .filter(x => x.value > 0)

  const movieRank = rankOf(curOrders, 'movieName')
  const cinemaRank = rankOf(curOrders, 'cinemaName')

  return {
    cards,
    trend,
    statusDist,
    movieRank,
    cinemaRank,
    userGrowth,
    hasData: curOrders.length > 0 || curUsers.length > 0 || curRefunds.length > 0
  }
}

/** 把聚合结果转成 ECharts option；统一配色与网格，Dashboard 只负责传参 */
export function buildChartOptions(stats) {
  const axisStyle = {
    axisLine: { lineStyle: { color: '#e8ecf3' } },
    axisLabel: { color: '#6b7280', fontSize: 11 },
    splitLine: { lineStyle: { color: '#f0f3f8' } }
  }
  const tooltip = { trigger: 'axis', axisPointer: { type: 'shadow' } }
  const grid = { left: 56, right: 24, top: 40, bottom: 30 }

  return {
    trend: {
      tooltip: { trigger: 'axis' },
      legend: { data: ['支付金额', '订单数'], right: 0, top: 0, textStyle: { fontSize: 11 } },
      grid: { ...grid, right: 48 },
      xAxis: { type: 'category', data: stats.trend.map(p => p.label), ...axisStyle },
      yAxis: [
        { type: 'value', name: '金额', ...axisStyle },
        { type: 'value', name: '订单', ...axisStyle, splitLine: { show: false } }
      ],
      series: [
        { name: '支付金额', type: 'line', smooth: true, itemStyle: { color: '#2b3a67' }, areaStyle: { color: 'rgba(43,58,103,0.10)' }, data: stats.trend.map(p => Number(p.amount.toFixed(2))) },
        { name: '订单数', type: 'bar', yAxisIndex: 1, barMaxWidth: 22, itemStyle: { color: '#e05a5a', borderRadius: [3, 3, 0, 0] }, data: stats.trend.map(p => p.count) }
      ]
    },
    statusDist: {
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      legend: { bottom: 0, textStyle: { fontSize: 11 } },
      color: ['#f5a524', '#21c07a', '#9ca3af', '#ef4444', '#2b3a67'],
      series: [{ type: 'pie', radius: ['42%', '68%'], center: ['50%', '45%'], avoidLabelOverlap: true, data: stats.statusDist }]
    },
    rank: (list, color) => ({
      tooltip: { ...tooltip, formatter: (p) => `${p[0].name}<br/>票房 ¥${Number(p[0].value).toFixed(2)}` },
      grid: { left: 120, right: 32, top: 16, bottom: 24 },
      xAxis: { type: 'value', ...axisStyle },
      yAxis: { type: 'category', data: list.map(x => x.name).reverse(), ...axisStyle, axisLabel: { color: '#6b7280', fontSize: 11, width: 110, overflow: 'truncate' } },
      series: [{ type: 'bar', barMaxWidth: 18, itemStyle: { color, borderRadius: [0, 4, 4, 0] }, data: list.map(x => x.value).reverse(), label: { show: true, position: 'right', fontSize: 10, formatter: (p) => `¥${Number(p.value).toFixed(0)}` } }]
    }),
    userGrowth: {
      tooltip: { trigger: 'axis' },
      grid,
      xAxis: { type: 'category', data: stats.userGrowth.map(p => p.label), ...axisStyle },
      yAxis: { type: 'value', minInterval: 1, ...axisStyle },
      series: [{ name: '累计用户', type: 'line', smooth: true, itemStyle: { color: '#d97706' }, areaStyle: { color: 'rgba(217,119,6,0.12)' }, data: stats.userGrowth.map(p => p.value) }]
    }
  }
}
