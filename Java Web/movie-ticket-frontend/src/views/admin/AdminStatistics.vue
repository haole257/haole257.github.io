<template>
  <div>
    <AdminPageHeader
      title="统计与导出"
      description="按日期区间统计票房、订单、退款与上座率，并支持导出订单 / 电影 / 影院明细 CSV"
    >
      <template #actions>
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="至"
          start-placeholder="开始日期" end-placeholder="结束日期" style="width: 250px" />
        <el-select v-model="exportType" style="width: 130px">
          <el-option label="订单明细" value="orders" />
          <el-option label="电影汇总" value="movies" />
          <el-option label="影院汇总" value="cinemas" />
        </el-select>
        <el-button type="primary" :loading="loading" @click="loadAll">
          <el-icon><Refresh /></el-icon>查询
        </el-button>
        <el-button :loading="exporting" @click="handleExport">
          <el-icon><Download /></el-icon>导出 CSV
        </el-button>
      </template>
    </AdminPageHeader>

    <div class="admin-stat-grid stats-stat-grid">
      <StatCard label="有效票房" :value="`¥${amount(overview.boxOffice)}`" color="#4F46E5" icon="TrendCharts" :loading="loading" foot="实付金额减退款" />
      <StatCard label="有效支付订单" :value="overview.paidOrders" color="#22C55E" icon="Tickets" :loading="loading" foot="已支付 / 已完成" />
      <StatCard label="退款金额" :value="`¥${amount(overview.refundAmount)}`" color="#F87171" icon="RefreshLeft" :loading="loading" :foot="`退款 ${overview.refundCount || 0} 笔`" />
      <StatCard label="场次上座率" :value="`${attendanceRate}%`" color="#F59E0B" icon="DataLine" :loading="loading" :foot="`售出 ${overview.soldSeats || 0} / ${overview.totalCapacity || 0} 座`" />
    </div>

    <div class="stats-extra">
      <div class="ui-surface extra-card"><span>新增用户</span><b>{{ overview.newUsers || 0 }}</b></div>
      <div class="ui-surface extra-card"><span>有效电子票</span><b>{{ overview.validTickets || 0 }}</b></div>
      <div class="ui-surface extra-card"><span>排片场次</span><b>{{ overview.scheduleCount || 0 }}</b></div>
      <div class="ui-surface extra-card"><span>在架电影</span><b>{{ overview.movieCount || 0 }}</b></div>
    </div>

    <ChartCard title="每日票房趋势" hint="按支付日期汇总有效订单金额与订单数" :option="trendOption" height="300px" />

    <div class="rank-grid">
      <div class="ui-surface rank-card">
        <h3 class="rank-title">电影票房排行 Top 10</h3>
        <el-table :data="statistics.topMovies || []" border size="small" empty-text="暂无数据">
          <el-table-column prop="movieTitle" label="电影" min-width="140" />
          <el-table-column prop="orders" label="订单数" width="85" align="right" />
          <el-table-column prop="tickets" label="有效票" width="85" align="right" />
          <el-table-column prop="amount" label="票房" width="110" align="right" :formatter="v => `¥${amount(v)}`" />
        </el-table>
      </div>
      <div class="ui-surface rank-card">
        <h3 class="rank-title">影院票房排行 Top 10</h3>
        <el-table :data="statistics.topCinemas || []" border size="small" empty-text="暂无数据">
          <el-table-column prop="cinemaName" label="影院" min-width="140" />
          <el-table-column prop="hallCount" label="影厅数" width="85" align="right" />
          <el-table-column prop="orders" label="订单数" width="85" align="right" />
          <el-table-column prop="amount" label="票房" width="110" align="right" :formatter="v => `¥${amount(v)}`" />
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import StatCard from '@/components/admin/StatCard.vue'
import ChartCard from '@/components/admin/ChartCard.vue'
import { getAdminStatistics, exportAdminStatistics } from '@/api/admin'
import { amount } from '@/utils/format'

const loading = ref(false)
const exporting = ref(false)
const dateRange = ref(null)
const exportType = ref('orders')
const statistics = reactive({ overview: {}, dailyTrend: [], topMovies: [], topCinemas: [] })
const overview = computed(() => statistics.overview || {})
const attendanceRate = computed(() => {
  const cap = Number(overview.value.totalCapacity || 0)
  return cap > 0 ? ((Number(overview.value.soldSeats || 0) / cap) * 100).toFixed(1) : '0.0'
})

const trendOption = computed(() => {
  const rows = statistics.dailyTrend || []
  return {
    tooltip: { trigger: 'axis' },
    legend: { data: ['票房(元)', '订单数'], textStyle: { color: '#C7D2E1' } },
    grid: { left: 50, right: 50, top: 40, bottom: 30 },
    xAxis: { type: 'category', data: rows.map(r => r.day), axisLabel: { color: '#8FA0B8' } },
    yAxis: [
      { type: 'value', axisLabel: { color: '#8FA0B8' }, splitLine: { lineStyle: { color: '#26324A' } } },
      { type: 'value', axisLabel: { color: '#8FA0B8' }, splitLine: { show: false } }
    ],
    series: [
      { name: '票房(元)', type: 'bar', data: rows.map(r => Number(r.amount || 0)), itemStyle: { color: '#6366F1', borderRadius: [4, 4, 0, 0] } },
      { name: '订单数', type: 'line', yAxisIndex: 1, data: rows.map(r => Number(r.orders || 0)), itemStyle: { color: '#FBBF24' }, smooth: true }
    ]
  }
})

async function loadAll() {
  loading.value = true
  try {
    const params = {}
    if (dateRange.value?.length === 2) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }
    Object.assign(statistics, await getAdminStatistics(params))
  } finally { loading.value = false }
}

async function handleExport() {
  exporting.value = true
  try {
    const params = { type: exportType.value }
    if (dateRange.value?.length === 2) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }
    const blob = await exportAdminStatistics(params)
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `统计报表_${exportType.value}_${new Date().toISOString().slice(0, 10)}.csv`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('CSV 报表已导出')
  } finally { exporting.value = false }
}

onMounted(loadAll)
</script>

<style scoped>
.stats-stat-grid { margin-bottom: 14px; }
.stats-extra { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-bottom: 16px; }
.extra-card { padding: 12px 16px; display: flex; align-items: center; justify-content: space-between; border-radius: 12px; }
.extra-card span { font-size: 12px; color: var(--text-muted-light); }
.extra-card b { font-size: 18px; color: var(--admin-text); }
.rank-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 16px; margin-top: 16px; }
.rank-card { padding: 16px; }
.rank-title { margin: 0 0 12px; font-size: 14px; color: var(--admin-text); }
@media (max-width: 960px) {
  .stats-extra, .rank-grid { grid-template-columns: 1fr; }
}
</style>
