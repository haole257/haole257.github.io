/**
 * 统一格式化工具：金额、时间、状态、手机号
 * 所有页面统一调用，避免各页重复实现
 */

export function amount(value, withSymbol = true) {
  const n = Number(value ?? 0)
  const text = (Number.isFinite(n) ? n : 0).toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',')
  return withSymbol ? `¥${text}` : text
}

export function number(value) {
  const n = Number(value ?? 0)
  return (Number.isFinite(n) ? n : 0).toLocaleString('zh-CN')
}

export function date(value) {
  if (!value) return '待定'
  return String(value).slice(0, 10)
}

export function dateTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

export function timeOnly(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(11, 16)
}

export function maskPhone(value) {
  const s = String(value || '')
  return /^\d{11}$/.test(s) ? `${s.slice(0, 3)}****${s.slice(7)}` : s || '-'
}

export function duration(minutes) {
  const m = Number(minutes || 0)
  if (m <= 0) return '-'
  const h = Math.floor(m / 60)
  const rest = m % 60
  return h > 0 ? `${h}小时${rest ? `${rest}分` : ''}` : `${rest}分钟`
}

const ORDER_STATUS = {
  1: { text: '待支付', type: 'warning' },
  2: { text: '已支付', type: 'success' },
  3: { text: '已取消', type: 'info' },
  4: { text: '已退票', type: 'danger' },
  5: { text: '已完成', type: 'success' }
}

const PAY_STATUS = {
  0: '未支付', 1: '已支付', 2: '已退款', 3: '部分退款'
}

export function orderStatusText(status) {
  return ORDER_STATUS[status]?.text || '未知'
}

export function orderStatusType(status) {
  return ORDER_STATUS[status]?.type || 'info'
}

export function payStatusText(status) {
  return PAY_STATUS[status] || '未知'
}

export function movieStatusText(status) {
  return ['待上映', '热映中', '已下映'][status] || '未知'
}

export function truncate(text, max = 60) {
  const s = String(text || '')
  return s.length > max ? `${s.slice(0, max)}…` : s
}
