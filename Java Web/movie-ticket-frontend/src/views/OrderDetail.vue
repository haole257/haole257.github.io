<template>
  <div class="page-container order-detail-page" v-loading="loading">
    <PageHeader title="订单详情" :description="`订单号 ${route.params.orderNo}`">
      <OrderStatusTag v-if="order" :status="order.orderStatus" />
    </PageHeader>

    <div v-if="order" class="od-grid">
      <div class="od-main">
        <el-alert v-if="order.orderStatus === 1 && countdown" type="warning" :closable="false" show-icon class="pay-tip"
          :title="`请在 ${countdown} 内完成支付，超时订单将自动取消并释放座位`" />

        <!-- 支付返回状态提示条已按需求隐藏；后台静默轮询与补偿出票逻辑保留 -->

        <!-- 支付成功结果反馈 -->
        <div v-if="order.orderStatus === 2 || order.orderStatus === 5" class="success-banner ui-surface">
          <div class="sb-icon"><el-icon :size="30"><SuccessFilled /></el-icon></div>
          <div class="sb-text">
            <h3>{{ order.orderStatus === 5 ? '观影已完成' : '支付成功，电子票已生成' }}</h3>
            <p class="ui-text-muted">订单号 {{ order.orderNo }} · 请在开场前出示下方二维码检票</p>
          </div>
          <el-button type="primary" plain size="small" @click="router.push('/')">继续购票</el-button>
        </div>

        <section class="ui-surface od-section">
          <div class="ui-section-head">
            <h2 class="ui-section-title">订单信息</h2>
            <span class="ui-section-sub">下单 {{ formatTime(order.createTime) }}</span>
          </div>

          <el-descriptions :column="2" border class="desc">
            <el-descriptions-item label="电影">{{ order.movieName }}</el-descriptions-item>
            <el-descriptions-item label="影院影厅">{{ order.cinemaName }} · {{ order.hallName }}</el-descriptions-item>
            <el-descriptions-item label="开场时间">{{ formatTime(order.startTime) }}</el-descriptions-item>
            <el-descriptions-item label="座位">{{ seatCodes }}</el-descriptions-item>
            <el-descriptions-item label="订单原价">¥ {{ order.originalAmount ?? order.totalAmount }}</el-descriptions-item>
            <el-descriptions-item label="优惠券">{{ order.couponName || '未使用' }}</el-descriptions-item>
            <el-descriptions-item label="优惠金额">- ¥ {{ order.discountAmount ?? 0 }}</el-descriptions-item>
            <el-descriptions-item label="实付金额">¥ {{ order.payAmount }}</el-descriptions-item>
            <el-descriptions-item label="退款金额">¥ {{ order.refundAmount }}</el-descriptions-item>
            <el-descriptions-item label="支付截止时间">{{ formatTime(order.expireTime) }}</el-descriptions-item>
            <el-descriptions-item label="支付时间">{{ formatTime(order.payTime) || '—' }}</el-descriptions-item>
            <el-descriptions-item label="下单时间">{{ formatTime(order.createTime) }}</el-descriptions-item>
          </el-descriptions>

          <div class="actions">
            <template v-if="order.orderStatus === 1">
              <el-button type="primary" :loading="alipayLoading" @click="handleAlipayPay">支付宝沙盒支付 ¥{{ order.payAmount }}</el-button>
              <el-button type="primary" plain :loading="paying" @click="handlePay">快捷模拟支付</el-button>
              <el-button :loading="cancelling" @click="handleCancel">取消订单</el-button>
            </template>
            <el-button v-if="order.orderStatus === 2" type="primary" plain @click="router.push(`/changes?orderNo=${order.orderNo}`)">申请改签</el-button>
            <el-button v-if="order.orderStatus === 2" type="warning" @click="refundDialog = true">申请退票</el-button>
            <el-button :loading="querying" @click="refreshAlipayStatus">立即刷新状态</el-button>
          </div>
        </section>

        <section v-if="order.tickets?.length" class="ui-surface od-section">
          <div class="ui-section-head">
            <h2 class="ui-section-title">电子票</h2>
            <span class="ui-section-sub">出示二维码检票</span>
          </div>
          <div class="ticket-list">
            <TicketCard v-for="ticket in order.tickets" :key="ticket.id"
              :ticket="ticket"
              :movie-name="order.movieName"
              :cinema-name="order.cinemaName"
              :hall-name="order.hallName"
              :start-time="order.startTime"
              :ticket-price="(order.items || []).find(i => i.seatCode === ticket.seatCode)?.ticketPrice" />
          </div>
          <p class="refund-rule">退票规则：距开场 30 分钟以上可申请，开场前 10 分钟内不可退；审核通过后自动释放座位并原路退款。</p>
        </section>

        <section v-if="order.payment" class="ui-surface od-section">
          <div class="ui-section-head"><h2 class="ui-section-title">支付记录</h2></div>
          <p class="muted">
            支付单号：{{ order.payment.paymentNo }} · 流水号：{{ order.payment.transactionNo || '—' }} ·
            渠道：{{ payMethodText(order.payment.payMethod) }} · 状态：{{ payStatusText(order.payment.payStatus) }}
          </p>
        </section>
      </div>

      <!-- 右侧金额摘要与快捷入口 -->
      <aside class="ui-surface od-aside">
        <h3 class="as-title">金额摘要</h3>
        <div class="as-row"><span>订单原价</span><b class="ui-tabular">¥ {{ order.originalAmount ?? order.totalAmount }}</b></div>
        <div v-if="Number(order.discountAmount || 0) > 0" class="as-row"><span>优惠券{{ order.couponName ? `（${order.couponName}）` : '' }}</span><b class="as-discount ui-tabular">- ¥ {{ order.discountAmount }}</b></div>
        <div class="as-row"><span>实付金额</span><b class="as-total ui-tabular">¥ {{ order.payAmount }}</b></div>
        <div class="as-row"><span>退款金额</span><b class="ui-tabular">¥ {{ order.refundAmount }}</b></div>
        <div class="as-divider" />
        <div class="as-row"><span>支付截止</span><b class="ui-ellipsis-1">{{ formatTime(order.expireTime) }}</b></div>
        <div class="as-row"><span>支付时间</span><b class="ui-ellipsis-1">{{ formatTime(order.payTime) || '—' }}</b></div>
        <div class="as-actions">
          <el-button class="ui-btn-md" @click="router.push('/orders')">我的订单</el-button>
          <el-button class="ui-btn-md" @click="router.push('/showtimes')">查看场次</el-button>
        </div>
      </aside>
    </div>

    <EmptyState v-else-if="!loading" type="empty" title="订单不存在" description="请返回订单列表查看其他订单"
      retry-text="我的订单" @retry="router.push('/orders')" />

    <!-- 站内扫码支付弹窗：真实沙箱当面付二维码 / 本地模拟二维码 -->
    <AlipayQrPayDialog v-model="qrPayVisible" :payload="qrPayPayload" @paid="handleQrPaid" />

    <el-dialog v-model="refundDialog" title="申请退票" width="440px">
      <el-form :model="refundForm" label-width="80px">
        <el-form-item label="退票原因">
          <el-input v-model="refundForm.reason" type="textarea" :rows="3" placeholder="请输入退票原因（选填）" maxlength="500" />
        </el-form-item>
      </el-form>
      <p class="muted">退票规则：距开场 30 分钟以上可申请，开场前 10 分钟内不可退；提交后由管理员审核。</p>
      <template #footer>
        <el-button @click="refundDialog = false">取消</el-button>
        <el-button type="warning" :loading="refunding" @click="handleRefund">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrderDetail, mockPay, cancelOrder, applyRefund } from '@/api/order'
import { createAlipayPay, queryAlipayPay } from '@/api/alipay'
import AlipayQrPayDialog from '@/components/AlipayQrPayDialog.vue'
import PageHeader from '@/components/PageHeader.vue'
import OrderStatusTag from '@/components/OrderStatusTag.vue'
import TicketCard from '@/components/TicketCard.vue'
import EmptyState from '@/components/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const paying = ref(false)
const alipayLoading = ref(false)
const cancelling = ref(false)
const refunding = ref(false)
const querying = ref(false)
const refundDialog = ref(false)
const qrPayVisible = ref(false)
const qrPayPayload = ref(null)
const order = ref(null)
const alipayStatus = ref(null)
const refundForm = ref({ reason: '' })
const now = ref(Date.now())
const POLL_INTERVAL = 5
const polling = ref(false)
const pollSeconds = ref(POLL_INTERVAL)
let timer = null
let statusInFlight = false
let lastStatusKey = ''

const seatCodes = computed(() => (order.value?.items || []).map(i => i.seatCode).join('、'))

const countdown = computed(() => {
  if (!order.value?.expireTime) return ''
  const expire = new Date(String(order.value.expireTime).replace(' ', 'T')).getTime()
  const diff = expire - now.value
  if (diff <= 0) return ''
  const m = Math.floor(diff / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${m} 分 ${String(s).padStart(2, '0')} 秒`
})

function statusText(s) {
  return { 1: '待支付', 2: '已支付', 3: '已取消', 4: '已退票', 5: '已完成' }[s] || '未知'
}
function statusTag(s) {
  return { 1: 'warning', 2: 'success', 3: 'info', 4: 'danger', 5: 'primary' }[s] || 'info'
}
function ticketStatusText(s) {
  return { 0: '待出票', 1: '有效', 2: '已检票', 3: '已退票', 4: '已过期' }[s] || '未知'
}
function payStatusText(s) {
  return { 0: '未支付', 1: '支付成功', 2: '支付失败', 3: '已退款' }[s] || '未知'
}
function payMethodText(m) {
  return { MOCK: '模拟支付', ALIPAY_SANDBOX: '支付宝沙箱', ALIPAY_MOCK: '支付宝沙箱(模拟收银台)' }[m] || m || '—'
}
function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 19) : ''
}

async function loadDetail() {
  loading.value = true
  try {
    order.value = await getOrderDetail(route.params.orderNo)
  } catch (e) {
    order.value = null
  } finally {
    loading.value = false
  }
}

async function handlePay() {
  paying.value = true
  try {
    await mockPay(order.value.orderNo)
    ElMessage.success('支付成功，电子票已生成')
    await loadDetail()
  } catch (e) {
    await loadDetail()
  } finally {
    paying.value = false
  }
}

async function handleAlipayPay() {
  alipayLoading.value = true
  try {
    const vo = await createAlipayPay(order.value.orderNo)
    if (vo.mode === 'ALREADY_PAID') {
      ElMessage.info(vo.tips || '订单已完成支付')
      await loadDetail()
      return
    }
    // 站内扫码支付（真实沙箱当面付 / 本地模拟）：打开弹窗，不再跳转外部收银台
    if (vo.qrCode) {
      qrPayPayload.value = vo
      qrPayVisible.value = true
      return
    }
    // 兼容降级 pay-mode=PAGE_PAY：优先提交 SDK 生成的自动表单（含 sign），否则跳转已签名 URL
    if (vo.mode === 'ALIPAY_SANDBOX') {
      if (vo.payForm) {
        const box = document.createElement('div')
        box.style.display = 'none'
        box.innerHTML = vo.payForm
        document.body.appendChild(box)
        const form = box.querySelector('form')
        if (form) {
          form.submit()
          return
        }
      }
      if (vo.payUrl) {
        window.location.href = vo.payUrl
        return
      }
      ElMessage.error('沙箱收银台地址生成失败')
      return
    }
    // 兜底：旧版本后端未返回 qrCode 时沿用本地模拟收银台路由
    if (vo.cashierUrl) await router.push(vo.cashierUrl)
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    alipayLoading.value = false
  }
}

/** 扫码弹窗完成支付：停止详情页轮询并刷新订单详情（电子票、支付记录） */
async function handleQrPaid() {
  stopPolling()
  await loadDetail()
}

// 弹窗打开期间由弹窗自己轮询，避免详情页与弹窗重复查询；关闭后订单仍待支付则恢复轮询
watch(qrPayVisible, v => {
  if (v) stopPolling()
  else if (order.value?.orderStatus === 1) startPolling()
})

// 获取支付宝支付返回状态：成功时主动补偿出票（本地无公网回调场景）
// 状态文本仅用于交互提示，页面不再展示状态提示条；notify=false 供自动轮询静默调用
async function fetchAlipayStatus(notify = true) {
  if (statusInFlight) return null
  statusInFlight = true
  try {
    const r = await queryAlipayPay(route.params.orderNo)
    const ok = r.compensated || r.tradeStatus === 'TRADE_SUCCESS' || r.tradeStatus === 'TRADE_FINISHED'
    alipayStatus.value = { text: r.statusText || r.tradeStatus || '未知状态' }
    const key = [r.tradeStatus, r.statusText, r.gatewayError, r.compensated].join('|')
    const changed = key !== lastStatusKey
    lastStatusKey = key
    if (ok) {
      if (notify || changed) ElMessage.success('支付结果已同步，电子票已生成')
      stopPolling()
      await loadDetail()
    } else if (notify && r.gatewayError) {
      ElMessage.warning(`支付状态查询失败：${alipayStatus.value.text}`)
    } else if (notify) {
      ElMessage.info(`支付状态：${alipayStatus.value.text}`)
    }
    return r
  } catch (e) {
    if (notify) ElMessage.error('支付状态查询失败')
  } finally {
    statusInFlight = false
  }
}

async function refreshAlipayStatus() {
  if (querying.value) return
  querying.value = true
  try {
    await fetchAlipayStatus(true)
  } finally {
    querying.value = false
  }
}

function startPolling() {
  polling.value = true
  pollSeconds.value = POLL_INTERVAL
}

function stopPolling() {
  polling.value = false
}

async function handleCancel() {
  try {
    await ElMessageBox.confirm('确认取消订单并释放座位吗？', '提示', { type: 'warning' })
    await cancelOrder(order.value.orderNo)
    ElMessage.success('订单已取消')
    await loadDetail()
  } catch (e) {}
}

async function handleRefund() {
  refunding.value = true
  try {
    await applyRefund(order.value.orderNo, refundForm.value.reason)
    ElMessage.success('退票申请已提交，等待管理员审核')
    refundDialog.value = false
    await loadDetail()
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    refunding.value = false
  }
}

onMounted(async () => {
  await loadDetail()
  // 单一定时器：同时驱动支付倒计时与状态自动轮询（每 5 秒静默查询一次）
  timer = setInterval(async () => {
    now.value = Date.now()
    if (!polling.value) return
    pollSeconds.value -= 1
    if (pollSeconds.value > 0) return
    pollSeconds.value = POLL_INTERVAL
    if (order.value && order.value.orderStatus !== 1) { stopPolling(); return }
    await fetchAlipayStatus(false)
    if (order.value && order.value.orderStatus !== 1) stopPolling()
  }, 1000)
  if (order.value?.orderStatus === 1) {
    startPolling()
    await fetchAlipayStatus(route.query.from === 'alipay')
  }
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
  stopPolling()
})
</script>

<style scoped>
.order-detail-page { padding-bottom: var(--space-5); }
.od-grid { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: var(--space-4); align-items: start; }
.od-main { min-width: 0; }
.pay-tip { margin-bottom: var(--space-3); }
.success-banner { display: flex; align-items: center; gap: var(--space-3); padding: var(--space-4); margin-bottom: var(--space-3); border-color: rgba(34, 197, 94, 0.35); }
.sb-icon { color: var(--ui-success); display: flex; }
.sb-text { flex: 1; min-width: 0; }
.sb-text h3 { margin: 0 0 4px; font-size: var(--font-md); color: var(--ui-text); }
.sb-text p { margin: 0; font-size: var(--font-xs); }
.od-section { padding: var(--space-5); margin-bottom: var(--space-3); }
.desc { margin-bottom: var(--space-4); }
.actions { display: flex; gap: var(--space-3); flex-wrap: wrap; }
.muted { color: var(--ui-muted); font-size: var(--font-sm); margin: 0; }
.ticket-list { display: flex; flex-wrap: wrap; gap: var(--space-3); }
.refund-rule { margin: var(--space-3) 0 0; font-size: var(--font-xs); color: var(--ui-dim); line-height: 1.7; }
.od-aside { position: sticky; top: 76px; padding: var(--space-4); }
.as-title { margin: 0 0 var(--space-4); font-size: var(--font-md); color: var(--ui-text); }
.as-row { display: flex; justify-content: space-between; gap: var(--space-3); font-size: var(--font-sm); padding: 7px 0; color: var(--ui-muted); }
.as-row b { color: var(--ui-text); font-weight: 600; }
.as-total { color: var(--ui-primary) !important; font-size: var(--font-md); }
.as-row b.as-discount { color: var(--ui-accent); }
.as-divider { border-top: 1px dashed var(--ui-border); margin: var(--space-3) 0; }
.as-actions { display: flex; flex-direction: column; gap: var(--space-2); margin-top: var(--space-4); }
.as-actions .el-button { margin-left: 0 !important; width: 100%; }

@media (max-width: 992px) {
  .od-grid { grid-template-columns: 1fr; }
  .od-aside { position: static; }
}
@media (max-width: 768px) {
  .od-section { padding: var(--space-4); }
}
</style>
