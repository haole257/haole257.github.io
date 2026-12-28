<template>
  <div class="page-container orders-page">
    <PageHeader title="我的订单" description="查看订单状态、完成支付与电子票" :back="false">
      <el-button :loading="loading" @click="loadOrders">刷新</el-button>
    </PageHeader>

    <section class="ui-surface order-toolbar">
      <div class="status-tabs">
        <button v-for="tab in statusTabs" :key="tab.value" type="button" class="tab"
          :class="{ 'is-active': orderStatus === tab.value }" @click="pickStatus(tab.value)">
          {{ tab.label }}
        </button>
      </div>
      <div class="search-box">
        <el-input v-model="keyword" placeholder="搜索订单号 / 电影 / 影院（当前页）" clearable style="width: 280px" />
      </div>
    </section>

    <div class="result-bar">
      <span class="ui-text-muted">本页 <b class="ui-text-accent ui-tabular">{{ visibleOrders.length }}</b> 笔 · 共 {{ total }} 笔订单</span>
      <span class="ui-text-dim">搜索在当前分页结果内匹配</span>
    </div>

    <!-- 待支付订单的支付返回状态提示条：静默轮询，支付成功后自动刷新列表 -->
    <div v-if="pendingOrders.length" class="pay-status-bar ui-surface">
      <span class="psb-dot" :class="{ 'is-live': payPolling }"></span>
      <div class="psb-text">
        <strong>支付状态</strong>
        <span class="ui-text-muted">
          {{ pendingOrders.length }} 笔待支付 · {{ payStatusText || '等待买家付款' }} ·
          {{ payPolling ? `自动刷新中（${pollCountdown}s）` : '自动刷新已暂停' }}
        </span>
      </div>
      <div class="psb-actions">
        <el-button size="small" :loading="payRefreshing" @click="refreshListPayStatus">立即刷新状态</el-button>
        <el-button size="small" type="primary" @click="goDetail(pendingOrders[0].orderNo)">去支付</el-button>
      </div>
    </div>

    <LoadingSkeleton v-if="loading" type="list" :rows="4" />

    <div v-else-if="visibleOrders.length" class="order-list">
      <article v-for="row in visibleOrders" :key="row.orderNo" class="order-card ui-surface ui-hover-lift">
        <div class="oc-head">
          <div class="oc-no ui-tabular">{{ row.orderNo }}</div>
          <OrderStatusTag :status="row.orderStatus" />
        </div>
        <div class="oc-body">
          <div class="oc-movie">
            <h3 class="ui-ellipsis-1">{{ row.movieName }}</h3>
            <p class="oc-line ui-ellipsis-1">{{ row.cinemaName }} · {{ row.hallName || '影厅' }}</p>
            <p class="oc-line ui-ellipsis-1">开场 {{ dateTime(row.startTime) }} · 座位 {{ seatCodes(row) }}</p>
          </div>
          <div class="oc-amount">
            <span class="ui-text-dim">实付</span>
            <b class="ui-tabular">{{ amount(row.payAmount) }}</b>
            <span class="ui-text-dim oc-date">{{ dateTime(row.createTime) }}</span>
          </div>
        </div>
        <div class="oc-actions">
          <el-button size="small" @click="goDetail(row.orderNo)">查看详情</el-button>
          <el-button v-if="row.orderStatus === 1" type="primary" size="small" @click="goDetail(row.orderNo)">去支付</el-button>
          <el-button v-if="row.orderStatus === 1" size="small" :loading="cancellingNo === row.orderNo" @click="handleCancel(row)">取消订单</el-button>
          <el-button v-if="row.orderStatus === 2" type="primary" plain size="small" @click="router.push(`/changes?orderNo=${row.orderNo}`)">改签</el-button>
          <el-button v-if="row.orderStatus === 2" type="warning" plain size="small" @click="goDetail(row.orderNo)">申请退票 / 电子票</el-button>
          <el-button v-if="row.orderStatus === 5 && row.movieId" size="small" plain @click="router.push(`/movies/${row.movieId}#reviews`)">评价影片</el-button>
        </div>
      </article>
    </div>

    <EmptyState v-else type="empty" :title="keyword ? '当前页没有匹配的订单' : '暂无订单'"
      :description="keyword ? '清空搜索词或切换订单状态试试' : '去首页挑一部电影，开启观影之旅'"
      :retry-text="keyword ? '清空搜索' : '去首页'" @retry="keyword ? (keyword = '') : router.push('/')" />

    <div v-if="total > pageSize" class="pagination-wrap">
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20]"
        layout="total, sizes, prev, pager, next"
        @size-change="handlePageChange"
        @current-change="loadOrders"
      />
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrders, cancelOrder } from '@/api/order'
import { queryAlipayPay } from '@/api/alipay'
import PageHeader from '@/components/PageHeader.vue'
import OrderStatusTag from '@/components/OrderStatusTag.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingSkeleton from '@/components/LoadingSkeleton.vue'
import { amount, dateTime } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const orders = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const orderStatus = ref(null)
const keyword = ref('')
const cancellingNo = ref('')
const payStatusText = ref('')
const payRefreshing = ref(false)
const payPolling = ref(false)
const pollCountdown = ref(5)
const POLL_INTERVAL = 5
let payTimer = null
let statusInFlight = false
let lastPayStatusKey = ''

const statusTabs = [
  { label: '全部', value: null },
  { label: '待支付', value: 1 },
  { label: '已支付', value: 2 },
  { label: '已取消', value: 3 },
  { label: '已退票', value: 4 },
  { label: '已完成', value: 5 }
]

const visibleOrders = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return orders.value
  return orders.value.filter(o =>
    [o.orderNo, o.movieName, o.cinemaName].some(v => String(v || '').toLowerCase().includes(kw)))
})

const pendingOrders = computed(() => orders.value.filter(o => o.orderStatus === 1))

function seatCodes(row) {
  return (row.items || []).map(i => i.seatCode).join('、') || '-'
}

function goDetail(orderNo) {
  router.push(`/orders/${orderNo}`)
}

function pickStatus(value) {
  orderStatus.value = value
  pageNum.value = 1
  loadOrders()
}

function handlePageChange() {
  pageNum.value = 1
  loadOrders()
}

async function loadOrders() {
  loading.value = true
  try {
    const data = await getOrders({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      orderStatus: orderStatus.value
    })
    orders.value = data.records || []
    total.value = data.total || 0
    if (pendingOrders.value.length && !payPolling.value) {
      startPayPolling()
      await fetchListPayStatus(false)
    } else if (!pendingOrders.value.length) {
      stopPayPolling()
    }
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    loading.value = false
  }
}

async function handleCancel(row) {
  try {
    await ElMessageBox.confirm(`确认取消订单 ${row.orderNo} 并释放座位吗？`, '取消订单', { type: 'warning' })
  } catch (e) {
    return
  }
  cancellingNo.value = row.orderNo
  try {
    await cancelOrder(row.orderNo)
    ElMessage.success('订单已取消，座位已释放')
    await loadOrders()
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    cancellingNo.value = ''
  }
}

function startPayPolling() {
  payPolling.value = true
  pollCountdown.value = POLL_INTERVAL
}

function stopPayPolling() {
  payPolling.value = false
}

async function fetchListPayStatus(notify = false) {
  if (statusInFlight || !pendingOrders.value.length) return null
  statusInFlight = true
  try {
    const r = await queryAlipayPay(pendingOrders.value[0].orderNo)
    payStatusText.value = r.statusText || r.tradeStatus || '暂无交易状态'
    const key = [r.tradeStatus, r.statusText, r.gatewayError, r.compensated].join('|')
    const changed = key !== lastPayStatusKey
    lastPayStatusKey = key
    const paid = r.compensated || r.tradeStatus === 'TRADE_SUCCESS' || r.tradeStatus === 'TRADE_FINISHED'
    if (paid) {
      if (notify || changed) ElMessage.success('支付结果已同步，订单状态已更新')
      stopPayPolling()
      await loadOrders()
    } else if (notify && r.gatewayError) {
      ElMessage.warning(`支付状态查询失败：${payStatusText.value}`)
    } else if (notify) {
      ElMessage.info(`支付状态：${payStatusText.value}`)
    }
    return r
  } catch (e) {
    if (notify) ElMessage.error('支付状态查询失败')
    return null
  } finally {
    statusInFlight = false
  }
}

async function refreshListPayStatus() {
  if (payRefreshing.value) return
  payRefreshing.value = true
  try {
    await fetchListPayStatus(true)
  } finally {
    payRefreshing.value = false
  }
}

onMounted(async () => {
  await loadOrders()
  payTimer = setInterval(async () => {
    if (!pendingOrders.value.length) { stopPayPolling(); return }
    if (!payPolling.value) return
    pollCountdown.value -= 1
    if (pollCountdown.value > 0) return
    pollCountdown.value = POLL_INTERVAL
    await fetchListPayStatus(false)
    if (!pendingOrders.value.length) stopPayPolling()
  }, 1000)
})

onBeforeUnmount(() => {
  if (payTimer) clearInterval(payTimer)
  stopPayPolling()
})
</script>

<style scoped>
.orders-page { padding-bottom: var(--space-5); }
.order-toolbar { display: flex; align-items: center; justify-content: space-between; gap: var(--space-3); flex-wrap: wrap; padding: 12px var(--space-4); margin-bottom: var(--space-3); }
.status-tabs { display: flex; gap: 4px; overflow-x: auto; }
.tab {
  flex: 0 0 auto;
  padding: 7px 14px;
  border: none;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--ui-muted);
  font-size: var(--font-sm);
  cursor: pointer;
  transition: all 0.2s;
}
.tab:hover { color: var(--ui-text); }
.tab.is-active { background: var(--color-primary); color: #FFFFFF; font-weight: 700; }
.result-bar { display: flex; justify-content: space-between; gap: var(--space-3); font-size: var(--font-xs); margin-bottom: var(--space-3); }
.pay-status-bar {
  display: flex; align-items: center; gap: var(--space-3); flex-wrap: wrap;
  padding: 10px var(--space-4); margin-bottom: var(--space-3);
  border: 1px solid var(--ui-border); border-left: 3px solid var(--ui-primary);
  border-radius: var(--radius-md);
}
.psb-dot { width: 8px; height: 8px; flex: 0 0 auto; border-radius: 50%; background: var(--ui-warning); }
.psb-dot.is-live { background: var(--ui-success); box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.18); }
.psb-text { flex: 1; min-width: 200px; display: flex; align-items: center; gap: var(--space-2); flex-wrap: wrap; font-size: var(--font-xs); }
.psb-text strong { color: var(--ui-text); font-size: var(--font-sm); }
.psb-actions { display: flex; align-items: center; gap: var(--space-2); flex: 0 0 auto; }
.order-list { display: flex; flex-direction: column; gap: var(--space-3); }
.order-card { padding: var(--space-4); }
.oc-head { display: flex; align-items: center; justify-content: space-between; padding-bottom: 10px; border-bottom: 1px solid var(--ui-border); }
.oc-no { font-size: var(--font-sm); font-weight: 700; color: var(--ui-muted); letter-spacing: 0.5px; }
.oc-body { display: flex; justify-content: space-between; gap: var(--space-4); padding: 14px 0; }
.oc-movie { flex: 1; min-width: 0; }
.oc-movie h3 { margin: 0 0 6px; font-size: var(--font-md); font-weight: 700; color: var(--ui-text); }
.oc-line { margin: 3px 0; font-size: var(--font-xs); color: var(--ui-muted); }
.oc-amount { flex: 0 0 auto; display: flex; flex-direction: column; align-items: flex-end; gap: 2px; font-size: 11px; }
.oc-amount b { font-size: var(--font-lg); color: var(--ui-primary); }
.oc-date { margin-top: 4px; }
.oc-actions { display: flex; align-items: center; gap: var(--space-2); flex-wrap: wrap; padding-top: 10px; border-top: 1px solid var(--ui-border); }
.planned { font-size: 11px; margin-left: auto; }
.pagination-wrap { display: flex; justify-content: center; margin-top: var(--space-5); }

@media (max-width: 768px) {
  .order-toolbar { padding: 12px; }
  .search-box .el-input { width: 100% !important; }
  .oc-body { flex-direction: column; gap: var(--space-2); }
  .oc-amount { align-items: flex-start; }
  .result-bar .ui-text-dim { display: none; }
}
</style>
