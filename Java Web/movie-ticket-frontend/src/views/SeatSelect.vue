<template>
  <div class="page-container seat-page">
    <PageHeader :title="seatMap?.movieName || '在线选座'"
      :description="`${seatMap?.cinemaName || '加载中'} · ${seatMap?.hallName || ''} · 票价 ${seatMap ? amount(seatMap.price) : '-'}`">
      <el-tag effect="dark" round type="warning">最多 6 座</el-tag>
    </PageHeader>

    <LoadingSkeleton v-if="loading" type="detail" :rows="5" />

    <template v-else-if="seatMap">
      <!-- 工具条：缩放、快速定位、清空 -->
      <section class="ui-surface seat-toolbar">
        <div class="tool-group">
          <span class="tool-label">座位缩放</span>
          <el-button size="small" circle :disabled="zoom <= 0.8" @click="zoom = Math.max(0.8, +(zoom - 0.2).toFixed(1))">−</el-button>
          <span class="zoom-value ui-tabular">{{ Math.round(zoom * 100) }}%</span>
          <el-button size="small" circle :disabled="zoom >= 1.6" @click="zoom = Math.min(1.6, +(zoom + 0.2).toFixed(1))">＋</el-button>
        </div>
        <div class="tool-group">
          <el-input v-model="quickCode" placeholder="快速定位座位号，如 5排8座" size="small" clearable
            style="width: 210px" @keyup.enter="locateSeat" />
          <el-button size="small" @click="locateSeat">定位</el-button>
          <el-button size="small" :disabled="!selectedIds.length" @click="clearSelection">清空选择</el-button>
        </div>
      </section>

      <!-- 屏幕方向 -->
      <section class="ui-surface seat-stage">
        <div class="screen">
          <span class="screen-line" />
          <span class="screen-text">银 幕 方 向 · SCREEN</span>
        </div>

        <div class="seat-viewport">
          <div class="seat-matrix" :style="{ transform: `scale(${zoom})` }">
            <div v-for="row in rows" :key="row.rowNo" class="seat-row">
              <span class="row-label">{{ row.rowNo }}排</span>
              <button
                v-for="seat in row.seats"
                :key="seat.seatId"
                :ref="el => setSeatRef(seat.seatId, el)"
                type="button"
                class="seat"
                :class="[seatClass(seat), { 'is-focused': focusedSeatId === seat.seatId }]"
                :disabled="!isSelectable(seat)"
                :title="`${seat.seatCode} · ${statusText(seat.status)}${seatTypeText(seat.seatType)}`"
                @click="toggleSeat(seat)"
              >
                <span class="seat-no">{{ seat.columnNo }}</span>
                <span v-if="seat.seatType" class="seat-type">{{ seat.seatType === 2 ? 'V' : (seat.seatType === 3 ? 'A' : '♥') }}</span>
              </button>
              <span class="row-label row-label--right">{{ row.rowNo }}排</span>
            </div>
          </div>
        </div>

        <div class="legend">
          <span><i class="dot available" />可选</span>
          <span><i class="dot selected" />已选</span>
          <span><i class="dot vip" />VIP</span>
          <span><i class="dot couple" />情侣座</span>
          <span><i class="dot accessible" />无障碍</span>
          <span><i class="dot sold" />已售/锁定</span>
          <span><i class="dot disabled" />维修/不可售</span>
          <span class="legend-tip">♥ 情侣座 · V VIP座 · A 无障碍座</span>
        </div>
      </section>
    </template>

    <EmptyState v-else type="empty" title="座位图加载失败" description="请返回场次列表重试" retry-text="重新加载" @retry="loadSeatMap" />

    <!-- 订单确认栏：常驻，实时显示已选座位、总价与剩余时间 -->
    <div v-if="seatMap" class="checkout-bar ui-surface">
      <div class="checkout-left">
        <div class="checkout-title">已选座位 <span class="ui-text-dim">{{ selectedIds.length }}/6</span></div>
        <div v-if="selectedCodes.length" class="seat-chips">
          <span v-for="code in selectedCodes" :key="code" class="seat-chip">{{ code }}</span>
        </div>
        <div v-else class="ui-text-dim">请点击座位图选择座位</div>
        <div class="checkout-coupon">
          <button type="button" class="coupon-trigger" :disabled="!selectedIds.length" @click="openCouponDialog">
            <span class="ct-label">优惠券</span>
            <span v-if="selectedCoupon" class="ct-value is-active">-{{ amount(selectedCoupon.discount) }} · {{ selectedCoupon.name }}</span>
            <span v-else-if="couponLoading" class="ct-value ui-text-dim">正在计算可用优惠券…</span>
            <span v-else-if="availableCoupons?.usable?.length" class="ct-value is-active">{{ availableCoupons.usable.length }} 张可用</span>
            <span v-else class="ct-value ui-text-dim">{{ selectedIds.length ? '暂无可用优惠券' : '选座后可选券' }}</span>
            <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
        <div v-if="lockCountdown" class="countdown ui-tabular">锁座剩余时间：{{ lockCountdown }}</div>
      </div>
      <div class="checkout-right">
        <div class="checkout-price">
          <span class="ui-text-dim">单价 {{ amount(seatMap?.price) }} × {{ selectedIds.length }}</span>
          <span v-if="selectedCoupon" class="ui-text-dim coupon-off">优惠 -{{ amount(selectedCoupon.discount) }}</span>
          <span class="total ui-tabular">{{ amount(payableAmount) }}</span>
        </div>
        <el-button :loading="locking" :disabled="!selectedIds.length" @click="handleLock">临时锁座</el-button>
        <el-button type="primary" class="ui-btn-lg btn-price" :disabled="selectedIds.length === 0" :loading="submitting" @click="openConfirmOrder">
          确认下单
        </el-button>
      </div>
    </div>

    <!-- 优惠券选择弹层：座位数变化时由 /api/coupons/available 重新试算，最终金额以后端下单为准 -->
    <el-dialog v-model="couponDialog" title="选择优惠券" width="min(560px, 92vw)">
      <div v-if="couponLoading" class="cd-loading ui-text-dim">正在计算可用优惠券…</div>
      <template v-else-if="availableCoupons">
        <div class="cd-summary ui-text-dim">
          订单原价 {{ amount(availableCoupons.originalAmount) }}（{{ availableCoupons.seatCount }} 张票）
        </div>
        <template v-if="availableCoupons.usable?.length">
          <div class="cd-section-title">可用优惠券（{{ availableCoupons.usable.length }}）</div>
          <div class="cd-list">
            <CouponCard v-for="c in availableCoupons.usable" :key="c.id" :coupon="c" mode="select"
              :available="true" :discount="c.discount" :pay-amount="c.payAmount" :selected="selectedCouponId === c.id"
              @select="chooseCoupon(c)" />
          </div>
        </template>
        <div v-else class="cd-empty ui-text-dim">当前订单暂无可用优惠券</div>
        <template v-if="availableCoupons.unusable?.length">
          <div class="cd-section-title">不可用（{{ availableCoupons.unusable.length }}）</div>
          <div class="cd-list">
            <CouponCard v-for="c in availableCoupons.unusable" :key="c.id" :coupon="c" mode="select"
              :available="false" :unavailable-reason="c.unavailableReason" />
          </div>
        </template>
      </template>
      <div v-else class="cd-empty ui-text-dim">暂无可选优惠券</div>
      <template #footer>
        <el-button @click="clearCoupon">不使用优惠券</el-button>
        <el-button type="primary" @click="couponDialog = false">完成</el-button>
      </template>
    </el-dialog>

    <!-- 确认订单弹窗：下单前复核影片、座位与应付金额 -->
    <el-dialog v-model="confirmDialog" title="确认订单" width="min(520px, 92vw)" :close-on-click-modal="false">
      <div class="confirm-order">
        <div class="co-movie">
          <h3>{{ seatMap?.movieName || '电影场次' }}</h3>
          <p>{{ seatMap?.cinemaName }} · {{ seatMap?.hallName }}</p>
          <p v-if="route.query.startTime">开场时间：{{ String(route.query.startTime).replace('T', ' ').slice(0, 16) }}</p>
        </div>
        <div class="co-row"><span>所选座位</span><b>{{ selectedSeatCodes.join('、') }}（共 {{ selectedIds.length }} 张）</b></div>
        <div class="co-row"><span>票价</span><span>{{ amount(seatMap?.price) }} × {{ selectedIds.length }}</span></div>
        <div v-if="selectedCoupon" class="co-row"><span>优惠券</span><span class="co-off">-{{ amount(selectedCoupon.discount) }} · {{ selectedCoupon.name }}</span></div>
        <div class="co-total"><span>应付金额</span><strong class="ui-tabular">{{ amount(payableAmount) }}</strong></div>
        <p class="co-tip">提交后请在 15 分钟内完成支付，超时将自动取消订单并释放座位。</p>
      </div>
      <template #footer>
        <el-button @click="confirmDialog = false">再选选</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreateOrder">确认并提交订单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getSeatMap, lockSeats, createOrder } from '@/api/order'
import { getAvailableCoupons } from '@/api/coupon'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingSkeleton from '@/components/LoadingSkeleton.vue'
import CouponCard from '@/components/CouponCard.vue'
import { amount } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const scheduleId = Number(route.params.scheduleId)
const loading = ref(false)
const locking = ref(false)
const submitting = ref(false)
const seatMap = ref(null)
const selectedIds = ref([])
const confirmDialog = ref(false)
const selectedSeatCodes = computed(() =>
  (seatMap.value?.seats || [])
    .filter(s => selectedIds.value.includes(s.seatId))
    .map(s => s.seatCode)
    .sort()
)
const lockExpireAt = ref(null)
const now = ref(Date.now())
const zoom = ref(1)
const quickCode = ref('')
const focusedSeatId = ref(null)
const seatRefs = new Map()
let timer = null

function setSeatRef(id, el) {
  if (el) seatRefs.set(id, el)
  else seatRefs.delete(id)
}

const rows = computed(() => {
  const grouped = new Map()
  for (const seat of seatMap.value?.seats || []) {
    if (!grouped.has(seat.rowNo)) grouped.set(seat.rowNo, [])
    grouped.get(seat.rowNo).push(seat)
  }
  return [...grouped.entries()]
    .sort((a, b) => a[0] - b[0])
    .map(([rowNo, seats]) => ({ rowNo, seats: seats.sort((a, b) => a.columnNo - b.columnNo) }))
})

const selectedCodes = computed(() => {
  const set = new Set(selectedIds.value)
  return (seatMap.value?.seats || []).filter(s => set.has(s.seatId)).map(s => s.seatCode)
})

const totalAmount = computed(() => Number(seatMap.value?.price || 0) * selectedIds.value.length)

// ---------- 优惠券（M5）：仅扩展确认栏与下单参数，锁座 / 定时器 / 座位图逻辑保持不变 ----------
const couponDialog = ref(false)
const couponLoading = ref(false)
const availableCoupons = ref(null)
const selectedCouponId = ref(null)
let couponTimer = null
let couponSeq = 0

const selectedCoupon = computed(() =>
  (availableCoupons.value?.usable || []).find(c => c.id === selectedCouponId.value) || null)

const payableAmount = computed(() => {
  const total = totalAmount.value
  const discount = Number(selectedCoupon.value?.discount || 0)
  return Math.max(0.01, Number((total - discount).toFixed(2)))
})

// 座位变化后防抖刷新可用券；取消全部座位时清空选券
function scheduleCouponRefresh() {
  if (couponTimer) clearTimeout(couponTimer)
  if (!selectedIds.value.length) {
    availableCoupons.value = null
    selectedCouponId.value = null
    couponLoading.value = false
    return
  }
  couponTimer = setTimeout(refreshCoupons, 300)
}

async function refreshCoupons() {
  const count = selectedIds.value.length
  if (!count) return
  const seq = ++couponSeq
  couponLoading.value = true
  try {
    const data = await getAvailableCoupons({ scheduleId, seatCount: count })
    if (seq !== couponSeq) return
    availableCoupons.value = data
    // 座位数量变化后原选中的券不再可用时自动取消，避免展示错误优惠
    if (selectedCouponId.value && !(data.usable || []).some(c => c.id === selectedCouponId.value)) {
      selectedCouponId.value = null
      ElMessage.info('座位数量变化，已取消不再满足条件的优惠券')
    }
  } catch (e) {
    if (seq !== couponSeq) return
    availableCoupons.value = null
    selectedCouponId.value = null
  } finally {
    if (seq === couponSeq) couponLoading.value = false
  }
}

function openCouponDialog() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请先选择座位')
    return
  }
  if (!availableCoupons.value || availableCoupons.value.seatCount !== selectedIds.value.length) {
    refreshCoupons()
  }
  couponDialog.value = true
}

function chooseCoupon(coupon) {
  selectedCouponId.value = coupon.id
  couponDialog.value = false
  ElMessage.success(`已选用「${coupon.name}」，预计优惠 ${amount(coupon.discount)}`)
}

function clearCoupon() {
  selectedCouponId.value = null
  couponDialog.value = false
}

const lockCountdown = computed(() => {
  if (!lockExpireAt.value) return ''
  const diff = lockExpireAt.value - now.value
  if (diff <= 0) return '锁座已超时，请重新选座'
  const m = Math.floor(diff / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${m} 分 ${String(s).padStart(2, '0')} 秒`
})

function isSelectable(seat) {
  return seat.status === 0 || seat.status === 3
}

function statusText(status) {
  return { 0: '可选', 1: '已锁定', 2: '已售出', 3: '已退票（可选）', 4: '维修不可售' }[status] || '未知'
}

function seatTypeText(type) {
  return { 1: ' · 情侣座', 2: ' · VIP座', 3: ' · 无障碍座' }[type] || ''
}

function seatClass(seat) {
  if (selectedIds.value.includes(seat.seatId)) return 'selected'
  if (seat.status === 0 || seat.status === 3) {
    if (seat.seatType === 3) return 'available accessible'
    if (seat.seatType === 2) return 'available vip'
    if (seat.seatType === 1) return 'available couple'
    return 'available'
  }
  if (seat.status === 1) return 'locked'
  if (seat.status === 2) return 'sold'
  return 'disabled'
}

function toggleSeat(seat) {
  if (!isSelectable(seat)) return
  const idx = selectedIds.value.indexOf(seat.seatId)
  if (idx >= 0) {
    selectedIds.value.splice(idx, 1)
  } else {
    if (selectedIds.value.length >= 6) {
      ElMessage.warning('单笔订单最多选择 6 个座位')
      return
    }
    selectedIds.value.push(seat.seatId)
  }
  scheduleCouponRefresh()
}

function clearSelection() {
  selectedIds.value = []
  focusedSeatId.value = null
  scheduleCouponRefresh()
}

function locateSeat() {
  const keyword = quickCode.value.trim()
  if (!keyword) return
  const seat = (seatMap.value?.seats || []).find(s =>
    s.seatCode === keyword || String(s.seatCode).includes(keyword))
  if (!seat) {
    ElMessage.info('未找到该座位号')
    return
  }
  focusedSeatId.value = seat.seatId
  nextTick(() => seatRefs.get(seat.seatId)?.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'center' }))
}

async function loadSeatMap() {
  loading.value = true
  try {
    seatMap.value = await getSeatMap(scheduleId)
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    loading.value = false
  }
}

async function handleLock() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请先选择座位')
    return
  }
  locking.value = true
  try {
    await lockSeats(scheduleId, selectedIds.value)
    // 临时锁座默认 10 分钟
    lockExpireAt.value = Date.now() + 10 * 60 * 1000
    ElMessage.success('座位已临时锁定，请在 10 分钟内提交订单')
    await loadSeatMap()
  } catch (e) {
    await loadSeatMap()
  } finally {
    locking.value = false
  }
}

function openConfirmOrder() {
  if (!selectedIds.value.length) return
  confirmDialog.value = true
}

async function submitCreateOrder() {
  submitting.value = true
  try {
    const payload = { scheduleId, seatIds: selectedIds.value }
    if (selectedCouponId.value) {
      payload.userCouponId = selectedCouponId.value
    }
    const order = await createOrder(payload)
    ElMessage.success('订单创建成功，请尽快完成支付')
    router.push(`/orders/${order.orderNo}`)
  } catch (e) {
    await loadSeatMap()
    scheduleCouponRefresh()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadSeatMap()
  timer = setInterval(() => { now.value = Date.now() }, 1000)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
  if (couponTimer) clearTimeout(couponTimer)
})
</script>

<style scoped>
.seat-page { padding-bottom: 110px; }
.seat-toolbar { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: var(--space-3); padding: 12px var(--space-4); margin-bottom: var(--space-3); }
.tool-group { display: flex; align-items: center; gap: var(--space-2); }
.tool-label { font-size: var(--font-sm); color: var(--ui-dim); }
.zoom-value { min-width: 46px; text-align: center; font-size: var(--font-sm); color: var(--ui-muted); }
.seat-stage { padding: var(--space-5) var(--space-4) var(--space-4); margin-bottom: var(--space-3); }
.screen { width: 66%; margin: 0 auto var(--space-5); text-align: center; }
.screen-line {
  display: block;
  height: 4px;
  border-radius: 50%;
  background: linear-gradient(90deg, transparent, var(--ui-primary), transparent);
  box-shadow: 0 -8px 24px rgba(79, 70, 229, 0.45);
}
.screen-text { display: block; margin-top: 8px; font-size: 11px; letter-spacing: 4px; color: var(--text-muted); }
.seat-viewport { overflow: auto; padding: var(--space-3) 0; }
.seat-matrix { display: flex; flex-direction: column; gap: 8px; align-items: center; transform-origin: top center; transition: transform 0.2s ease; }
.seat-row { display: flex; align-items: center; gap: 6px; }
.row-label { width: 40px; text-align: right; font-size: 11px; color: var(--ui-dim); margin-right: 6px; flex: 0 0 auto; }
.row-label--right { text-align: left; margin: 0 0 0 6px; }
.seat {
  position: relative;
  width: 30px; height: 30px; border-radius: 6px 6px 2px 2px;
  border: 1px solid transparent; font-size: 12px; cursor: pointer;
  transition: transform 0.12s, box-shadow 0.12s;
  display: flex; align-items: center; justify-content: center;
}
.seat:not(:disabled):hover { transform: translateY(-2px); }
/* V1.0 座位图 7 态配色：颜色 + 图形/文字双重区分（WCAG AA） */
.seat.available { background: var(--seat-available); border-color: var(--seat-available); color: var(--seat-available-text); }
.seat.available.vip { background: var(--seat-vip); border-color: var(--seat-vip); color: var(--seat-vip-text); }
.seat.available.couple { background: var(--seat-couple); border-color: var(--seat-couple); color: var(--seat-couple-text); }
.seat.available.accessible { background: var(--seat-accessible); border-color: var(--seat-accessible); color: var(--seat-accessible-text); }
.seat.selected { background: var(--seat-selected); border: 2px solid #FFFFFF; color: var(--seat-selected-text); box-shadow: 0 0 0 2px rgba(79, 70, 229, 0.45); }
.seat.locked,
.seat.sold {
  background: repeating-linear-gradient(135deg, var(--seat-sold), var(--seat-sold) 4px, #3B475B 4px, #3B475B 7px);
  border-color: var(--seat-sold-text);
  color: #CBD5E1;
  cursor: not-allowed;
}
.seat.sold::after { content: '×'; position: absolute; bottom: -2px; right: 2px; font-size: 10px; font-weight: 700; }
.seat.locked::after { content: '锁'; position: absolute; bottom: -2px; right: 1px; font-size: 8px; font-weight: 700; }
.seat.disabled {
  background: var(--seat-unavailable);
  border-color: var(--seat-unavailable-text);
  color: var(--seat-unavailable-text);
  cursor: not-allowed;
}
.seat.disabled::after { content: '—'; position: absolute; bottom: -2px; right: 2px; font-size: 10px; }
.seat.is-focused { box-shadow: 0 0 0 3px var(--border-focus); }
.seat-type { position: absolute; top: -5px; right: -3px; font-size: 8px; color: var(--color-price-dark); font-weight: 700; }
.legend { display: flex; justify-content: center; flex-wrap: wrap; gap: 14px; margin-top: var(--space-4); font-size: 11px; color: var(--text-secondary); }
.legend span { display: flex; align-items: center; gap: 6px; }
.legend-tip { color: var(--text-muted); }
.dot { display: inline-block; width: 12px; height: 12px; border-radius: 3px; }
.dot.available { background: var(--seat-available); }
.dot.selected { background: var(--seat-selected); border: 1px solid #FFFFFF; }
.dot.vip { background: var(--seat-vip); }
.dot.couple { background: var(--seat-couple); }
.dot.accessible { background: var(--seat-accessible); }
.dot.sold { background: var(--seat-sold); border: 1px solid var(--seat-sold-text); }
.dot.disabled { background: var(--seat-unavailable); border: 1px solid var(--seat-unavailable-text); }

.checkout-bar {
  position: sticky;
  bottom: 12px;
  z-index: 20;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-4);
  flex-wrap: wrap;
  padding: var(--space-3) var(--space-4);
  background: rgba(30, 41, 59, 0.96);
  backdrop-filter: blur(12px);
}
.checkout-left { flex: 1; min-width: 240px; }
.checkout-title { font-size: var(--font-sm); font-weight: 700; color: var(--ui-text); margin-bottom: 6px; }
.seat-chips { display: flex; flex-wrap: wrap; gap: 6px; }
.seat-chip { padding: 2px 8px; border-radius: var(--radius-pill); background: rgba(79, 70, 229, 0.20); color: #C7D2FE; border: 1px solid rgba(99, 102, 241, 0.45); font-size: 11px; }
.countdown { margin-top: 6px; font-size: var(--font-xs); color: var(--color-warning); font-weight: 600; }
.checkout-right { display: flex; align-items: center; gap: var(--space-3); flex-wrap: wrap; }
.checkout-price { display: flex; flex-direction: column; align-items: flex-end; font-size: 11px; }
.coupon-off { color: var(--color-price-dark); }
.total { font-size: var(--font-lg); font-weight: 800; color: var(--color-price-dark); }

/* 优惠券选择（M5） */
.checkout-coupon { margin-top: 8px; }
.coupon-trigger {
  display: inline-flex; align-items: center; gap: 8px; max-width: 100%;
  padding: 4px 12px; border-radius: var(--radius-pill);
  border: 1px dashed rgba(245, 158, 11, 0.55); background: rgba(245, 158, 11, 0.08);
  color: var(--ui-text); font-size: var(--font-xs); cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
}
.coupon-trigger:not(:disabled):hover { border-color: var(--color-price); background: rgba(245, 158, 11, 0.16); }
.coupon-trigger:disabled { opacity: 0.55; cursor: not-allowed; }
.ct-label { color: var(--ui-muted); }
.ct-value { font-weight: 600; }
.ct-value.is-active { color: var(--ui-accent); }
.cd-loading, .cd-empty { padding: 18px 0; text-align: center; font-size: var(--font-sm); }
.cd-summary { margin-bottom: var(--space-3); font-size: var(--font-xs); }
.cd-section-title { margin: var(--space-3) 0 var(--space-2); font-size: var(--font-sm); font-weight: 700; color: var(--ui-text); }
.cd-list { display: flex; flex-direction: column; gap: var(--space-2); max-height: 52vh; overflow-y: auto; padding-right: 2px; }

.confirm-order { display: flex; flex-direction: column; gap: 12px; }
.co-movie h3 { margin: 0 0 4px; font-size: 17px; color: var(--ui-text); }
.co-movie p { margin: 2px 0; font-size: 12px; color: var(--ui-muted); }
.co-row { display: flex; justify-content: space-between; gap: 12px; padding: 10px 0; border-top: 1px solid var(--ui-border); font-size: 13px; color: var(--ui-muted); }
.co-row b { color: var(--ui-text); }
.co-off { color: var(--ui-accent); font-weight: 700; }
.co-total { display: flex; justify-content: space-between; align-items: baseline; padding-top: 12px; border-top: 1px solid var(--ui-border); font-size: 14px; color: var(--ui-text); }
.co-total strong { font-size: 24px; color: var(--ui-accent); }
.co-tip { margin: 0; padding: 8px 10px; border-radius: 8px; background: var(--ui-warning-soft, rgba(245, 158, 11, .12)); color: var(--ui-warning, #FBBF24); font-size: 12px; }

@media (max-width: 768px) {
  .seat-stage { padding: var(--space-4) var(--space-2); }
  .row-label--right { display: none; }
  .checkout-bar { bottom: 66px; }
  .checkout-right { width: 100%; justify-content: space-between; }
}
</style>
