import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

const THEME_KEY = 'movie_app_theme'
const PENDING_KEY = 'movie_pending_order'
const UNREAD_KEY = 'movie_unread_count'

function safeParse(raw) {
  try {
    return raw ? JSON.parse(raw) : null
  } catch (e) {
    return null
  }
}

/**
 * 应用级状态：主题、待支付订单（刷新后恢复倒计时）、消息未读数
 * 与 store/user.js 的登录态相互独立，不改动原有逻辑
 */
export const useAppStore = defineStore('app', () => {
  const theme = ref(localStorage.getItem(THEME_KEY) || 'cinema')
  const pendingOrder = ref(safeParse(localStorage.getItem(PENDING_KEY)))
  const unreadCount = ref(Number(localStorage.getItem(UNREAD_KEY) || 0))

  const isCinema = computed(() => theme.value === 'cinema')
  const hasPendingOrder = computed(() => Boolean(pendingOrder.value?.orderNo))

  function applyTheme(next) {
    theme.value = next === 'admin' ? 'admin' : 'cinema'
    localStorage.setItem(THEME_KEY, theme.value)
    if (typeof document !== 'undefined') {
      document.body.dataset.theme = theme.value
    }
  }

  /** 由路由推导主题：管理端浅色，其余用户端深色影院风 */
  function syncThemeByRoute(route) {
    const admin = Boolean(route?.meta?.requiresAdmin) || String(route?.path || '').startsWith('/admin')
    applyTheme(admin ? 'admin' : 'cinema')
  }

  function setPendingOrder(orderNo, expireTime) {
    const value = orderNo ? { orderNo, expireTime: expireTime || null, savedAt: Date.now() } : null
    pendingOrder.value = value
    if (value) {
      localStorage.setItem(PENDING_KEY, JSON.stringify(value))
    } else {
      localStorage.removeItem(PENDING_KEY)
    }
  }

  function clearPendingOrder() {
    setPendingOrder(null)
  }

  /** 清理已过期的待支付订单记录，返回剩余秒数（无记录返回 0） */
  function pendingSecondsLeft() {
    const expire = pendingOrder.value?.expireTime
    if (!expire) return 0
    const left = Math.floor((new Date(expire).getTime() - Date.now()) / 1000)
    if (left <= 0) {
      clearPendingOrder()
      return 0
    }
    return left
  }

  function setUnreadCount(count) {
    unreadCount.value = Math.max(0, Number(count) || 0)
    localStorage.setItem(UNREAD_KEY, String(unreadCount.value))
  }

  return {
    theme, isCinema, pendingOrder, hasPendingOrder, unreadCount,
    applyTheme, syncThemeByRoute, setPendingOrder, clearPendingOrder,
    pendingSecondsLeft, setUnreadCount
  }
})
