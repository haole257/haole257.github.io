<template>
  <div>
    <AdminPageHeader
      title="改签记录"
      description="查看用户自助改签与票价差额；确认结算后同步更新订单实付或退款金额"
    />

    <div class="admin-stat-grid change-stat-grid">
      <StatCard label="改签总数" :value="stats.total" color="#4F46E5" icon="Sort" :loading="loading" foot="全部改签单" />
      <StatCard label="待结算差额" :value="stats.pending" color="#F59E0B" icon="Clock" :loading="loading" foot="需管理员确认" />
      <StatCard label="已结算" :value="stats.settled" color="#22C55E" icon="CircleCheck" :loading="loading" foot="补差价或已退款" />
    </div>

    <AdminTable
      v-model:pageNum="pageNum"
      v-model:pageSize="pageSize"
      :data="list"
      :columns="columns"
      :loading="tableLoading"
      :total="total"
      storage-key="admin_changes"
      export-name="改签记录"
      :operation-width="140"
      @change="loadChanges"
      @refresh="loadAll"
    >
      <template #toolbar>
        <el-input v-model="query.keyword" placeholder="搜索订单号/改签单号/用户" clearable style="width: 230px" @keyup.enter="handleSearch" />
        <el-select v-model="query.payStatus" placeholder="差额状态" clearable style="width: 150px">
          <el-option label="待处理" :value="0" />
          <el-option label="已补差价" :value="1" />
          <el-option label="已退款" :value="2" />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </template>
      <template #col-payStatus="{ row }">
        <el-tag size="small" :type="row.payStatus === 1 ? 'success' : row.payStatus === 2 ? 'warning' : 'info'" effect="plain">
          {{ payStatusLabel(row.payStatus) }}
        </el-tag>
      </template>
      <template #col-diffAmount="{ row }">
        <b :class="Number(row.diffAmount) > 0 ? 'amount-due' : Number(row.diffAmount) < 0 ? 'amount-refund' : ''">
          {{ Number(row.diffAmount) > 0 ? '+' : '' }}{{ amount(row.diffAmount) }}
        </b>
      </template>
      <template #operation="{ row }">
        <el-button v-if="row.payStatus === 0" link type="success" @click="handleSettle(row)">确认结算</el-button>
        <span v-else class="cell-sub">已完成</span>
      </template>
    </AdminTable>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import StatCard from '@/components/admin/StatCard.vue'
import { getAdminChangeStats, getAdminChanges, settleAdminChange } from '@/api/admin'
import { amount } from '@/utils/format'

const loading = ref(false)
const tableLoading = ref(false)
const stats = reactive({ total: 0, pending: 0, settled: 0 })
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const query = reactive({ keyword: '', payStatus: null })

const columns = [
  { prop: 'changeNo', label: '改签单号', width: 175 },
  { prop: 'orderNo', label: '原订单号', width: 195 },
  { prop: 'nickname', label: '用户', width: 140, formatter: (v, row) => v ? `${v}（${row.username || '-'}）` : (row.username || '-') },
  { prop: 'movieTitle', label: '电影', minWidth: 140 },
  { prop: 'oldStartTime', label: '原场次', width: 160, formatter: v => fmt(v) },
  { prop: 'newStartTime', label: '新场次', width: 160, formatter: v => fmt(v) },
  { prop: 'diffAmount', label: '票价差额', width: 110, align: 'right' },
  { prop: 'payStatus', label: '差额状态', width: 110 },
  { prop: 'createTime', label: '改签时间', width: 165, formatter: v => fmt(v) }
]

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 16) : '-' }
function payStatusLabel(v) { return { 0: '待处理', 1: '已补差价', 2: '已退款' }[v] || '-' }

async function loadStats() { Object.assign(stats, await getAdminChangeStats()) }
async function loadChanges() {
  tableLoading.value = true
  try {
    const res = await getAdminChanges({ ...query, pageNum: pageNum.value, pageSize: pageSize.value })
    list.value = res.records || []
    total.value = res.total || 0
  } finally { tableLoading.value = false }
}
async function loadAll() {
  loading.value = true
  try { await Promise.all([loadStats(), loadChanges()]) } finally { loading.value = false }
}
function handleSearch() { pageNum.value = 1; loadChanges() }
function handleReset() { query.keyword = ''; query.payStatus = null; handleSearch() }

async function handleSettle(row) {
  const diff = Number(row.diffAmount)
  const tip = diff > 0 ? `需补差价 ${amount(diff)}` : `需退差价 ${amount(-diff)}`
  await ElMessageBox.confirm(`确定确认改签单「${row.changeNo}」的差额结算（${tip}）？确认后将同步更新订单实付/退款金额。`,
    '确认结算', { type: 'warning' })
  await settleAdminChange(row.id, true)
  ElMessage.success('差额已结算')
  await loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.change-stat-grid { margin-bottom: 16px; }
.cell-sub { color: var(--text-muted-light); font-size: 12px; }
.amount-due { color: #F87171; }
.amount-refund { color: #22C55E; }
</style>
