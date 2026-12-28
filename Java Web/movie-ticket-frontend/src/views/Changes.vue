<template>
  <div class="page-container changes-page">
    <PageHeader title="订单改签" description="选择同影片的其他场次，同事务完成换座与改签记录" :back="false" />

    <div v-if="!orderNo" class="ui-surface change-entry">
      <h2 class="ui-section-title">选择要改签的订单</h2>
      <p class="ui-section-sub">仅已支付、未退票且距开场超过 2 小时的订单支持改签</p>
      <div class="entry-actions">
        <el-input v-model="inputOrderNo" placeholder="请输入订单号，如 MT202612..." clearable style="width: 280px" />
        <el-button type="primary" @click="startChange">查询可改签场次</el-button>
        <el-button @click="router.push('/orders')">查看我的订单</el-button>
      </div>
      <h3 class="sub-title">我的改签记录</h3>
      <el-table v-loading="loading" :data="myChanges" border empty-text="暂无改签记录">
        <el-table-column prop="changeNo" label="改签单号" width="175" />
        <el-table-column prop="orderNo" label="订单号" width="190" />
        <el-table-column prop="movieTitle" label="电影" min-width="130" />
        <el-table-column prop="newStartTime" label="新场次" width="160" :formatter="v => fmt(v)" />
        <el-table-column prop="diffAmount" label="差额" width="100" align="right" :formatter="v => amount(v)" />
        <el-table-column prop="payStatus" label="状态" width="110" :formatter="v => payStatusLabel(v)" />
        <el-table-column prop="createTime" label="时间" width="160" :formatter="v => fmt(v)" />
      </el-table>
    </div>

    <div v-else class="ui-surface change-wizard">
      <div class="ui-section-head">
        <h2 class="ui-section-title">改签订单：{{ orderNo }}</h2>
        <el-button @click="orderNo = ''; options = []">返回</el-button>
      </div>
      <div v-loading="loading">
        <div v-if="options.length" class="option-grid">
          <div v-for="s in options" :key="s.id" class="option-card" :class="{ 'is-active': selectedId === s.id }"
            @click="selectedId = s.id">
            <div class="oc-head">
              <b>{{ fmt(s.startTime) }}</b>
              <span class="oc-price">{{ amount(s.price) }}</span>
            </div>
            <div class="oc-meta">{{ s.cinemaName }} · {{ s.hallName }}</div>
            <div class="oc-meta">余座 {{ s.availableSeats }} · {{ s.languageVersion || '普通话' }}</div>
          </div>
        </div>
        <EmptyState v-else type="empty" title="暂无可改签场次" description="该订单暂无符合条件的同影片场次，可稍后再试或申请退票" />
        <div v-if="selectedSchedule" class="wizard-foot">
          <span>新场次票价 {{ amount(selectedSchedule.price) }}，差额将在改签后由管理员结算</span>
          <el-button type="primary" :loading="submitting" @click="submitChange">确认改签</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import { getChangeableSchedules, getMyChanges, applyChange } from '@/api/change'
import { amount } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const submitting = ref(false)
const inputOrderNo = ref(String(route.query.orderNo || ''))
const orderNo = ref(String(route.query.orderNo || ''))
const options = ref([])
const selectedId = ref(null)
const myChanges = ref([])

const selectedSchedule = computed(() => options.value.find(s => s.id === selectedId.value) || null)

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 16) : '-' }
function payStatusLabel(v) { return { 0: '待结算', 1: '已补差价', 2: '已退款' }[v] || '-' }

async function loadMyChanges() {
  const res = await getMyChanges({ pageNum: 1, pageSize: 20 })
  myChanges.value = res.records || []
}

async function startChange() {
  if (!inputOrderNo.value.trim()) { ElMessage.warning('请输入订单号'); return }
  loading.value = true
  try {
    const res = await getChangeableSchedules(inputOrderNo.value.trim())
    orderNo.value = inputOrderNo.value.trim()
    options.value = res || []
    selectedId.value = options.value[0]?.id || null
  } finally { loading.value = false }
}

async function submitChange() {
  if (!selectedSchedule.value) return
  await ElMessageBox.confirm(
    `确定将订单 ${orderNo.value} 改签至 ${fmt(selectedSchedule.value.startTime)}（${selectedSchedule.value.cinemaName} · ${selectedSchedule.value.hallName}）？`,
    '确认改签', { type: 'warning' }
  )
  submitting.value = true
  try {
    await applyChange({ orderNo: orderNo.value, newScheduleId: selectedSchedule.value.id })
    ElMessage.success('改签成功，座位与电子票已同步更新')
    orderNo.value = ''
    options.value = []
    await loadMyChanges()
    router.push('/orders')
  } finally { submitting.value = false }
}

onMounted(async () => {
  await loadMyChanges()
  if (orderNo.value) await startChange()
})
</script>

<style scoped>
.changes-page { padding-bottom: 40px; }
.change-entry, .change-wizard { padding: 20px; }
.entry-actions { display: flex; gap: 10px; flex-wrap: wrap; margin: 14px 0 22px; }
.sub-title { margin: 0 0 12px; font-size: 15px; color: var(--ui-text); }
.option-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 12px; margin: 16px 0; }
.option-card { padding: 14px; border: 1px solid var(--ui-border); border-radius: var(--radius-sm); cursor: pointer; background: var(--ui-surface); }
.option-card.is-active { border-color: var(--ui-accent); box-shadow: 0 0 0 2px rgba(99, 102, 241, .2); }
.oc-head { display: flex; justify-content: space-between; align-items: center; }
.oc-head b { font-size: 15px; color: var(--ui-text); }
.oc-price { font-weight: 700; color: var(--ui-accent); }
.oc-meta { margin-top: 6px; font-size: 12px; color: var(--ui-muted); }
.wizard-foot { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding-top: 14px; border-top: 1px solid var(--ui-border); font-size: 13px; color: var(--ui-muted); }
</style>
