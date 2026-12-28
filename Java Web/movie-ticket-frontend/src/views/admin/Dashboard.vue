<template>
  <div>
    <AdminPageHeader title="数据看板" description="基于现有管理端接口实时聚合，所有数值均为真实订单 / 用户 / 退款数据">
      <template #actions>
        <el-select v-model="range" style="width: 130px" @change="loadData">
          <el-option v-for="r in RANGE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
        </el-select>
        <el-button type="primary" :loading="loading" @click="loadData">
          <el-icon><Refresh /></el-icon>刷新数据
        </el-button>
      </template>
    </AdminPageHeader>

    <el-alert v-if="errors.length" type="warning" :closable="false" show-icon class="dash-alert"
      :title="`部分数据加载失败：${errors.join('；')}，相关指标可能为 0`" />
    <el-alert v-else-if="truncated" type="info" :closable="false" show-icon class="dash-alert"
      title="数据量已达前端聚合上限（2000 条 / 接口），统计结果可能不完整；M7 将切换为后端统计接口" />

    <div class="admin-stat-grid">
      <StatCard
        v-for="card in stats.cards"
        :key="card.label"
        :label="card.label"
        :value="card.value"
        :icon="card.icon"
        :color="card.color"
        :trend="card.trend"
        :foot="card.foot"
        :loading="loading"
      />
    </div>

    <div class="admin-chart-grid">
      <ChartCard title="销售趋势" hint="按日统计支付金额与订单数" :option="options.trend"
        :empty="!hasTrend" :loading="loading" />
      <ChartCard title="订单状态分布" :option="options.statusDist"
        :empty="!stats.statusDist.length" :loading="loading" />
      <ChartCard title="电影票房排行" hint="有效支付订单 Top 8" :option="movieRankOption"
        :empty="!stats.movieRank.length" :loading="loading" />
      <ChartCard title="影院票房排行" hint="有效支付订单 Top 8" :option="cinemaRankOption"
        :empty="!stats.cinemaRank.length" :loading="loading" />
      <ChartCard title="用户增长趋势" hint="累计新增用户" :option="options.userGrowth"
        :empty="!stats.userGrowth.some(p => p.value > 0)" :loading="loading" />
      <div class="admin-card dash-placeholder">
        <div class="admin-card-title">
          <span>更多统计维度</span><span class="admin-card-hint">M7 接入</span>
        </div>
        <el-empty :image-size="60" description="上座率 / 退票率 / 支付方式占比 / Excel 导出">
          <span class="dash-placeholder-text">需后端统计接口与汇总表支持，本批次不填充示例数据</span>
        </el-empty>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import StatCard from '@/components/admin/StatCard.vue'
import ChartCard from '@/components/admin/ChartCard.vue'
import { fetchAllAdminData, computeStats, buildChartOptions, RANGE_OPTIONS } from '@/utils/adminStats'

const loading = ref(false)
const range = ref('7d')
const raw = ref({ orders: [], users: [], refunds: [] })
const errors = ref([])
const truncated = ref(false)

const stats = computed(() => computeStats(raw.value, range.value))
const options = computed(() => buildChartOptions(stats.value))
const movieRankOption = computed(() => options.value.rank(stats.value.movieRank, '#4F46E5'))
const cinemaRankOption = computed(() => options.value.rank(stats.value.cinemaRank, '#7C3AED'))
const hasTrend = computed(() => stats.value.trend.some(p => p.count > 0 || p.amount > 0))

async function loadData() {
  loading.value = true
  try {
    const data = await fetchAllAdminData()
    raw.value = data
    errors.value = data.errors || []
    truncated.value = data.truncated
  } catch (e) {
    errors.value = [e?.message || '数据加载失败']
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.dash-alert { margin-bottom: 16px; }
.dash-placeholder { min-height: 340px; }
.dash-placeholder-text { font-size: 11px; color: var(--admin-muted); }
</style>
