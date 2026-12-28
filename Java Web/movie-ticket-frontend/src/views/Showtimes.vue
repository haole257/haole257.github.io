<template>
  <div class="page-container showtimes-page">
    <PageHeader title="排片场次" description="按日期、影院、影片与时间段筛选，找到合适的一场" :back="false">
      <el-button :loading="loading" @click="loadSchedules">刷新</el-button>
    </PageHeader>

    <!-- 筛选区：全部使用现有 /api/schedules、/api/cinemas、/api/movies 参数，本地二次筛选 -->
    <section class="ui-surface filter-panel">
      <div class="filter-row">
        <span class="filter-label">日期</span>
        <div class="date-chips">
          <button type="button" class="chip" :class="{ 'is-active': !query.date }" @click="pickDate(null)">全部</button>
          <button v-for="d in dateChips" :key="d.value" type="button" class="chip"
            :class="{ 'is-active': query.date === d.value }" @click="pickDate(d.value)">
            <b>{{ d.label }}</b><small>{{ d.week }}</small>
          </button>
        </div>
      </div>

      <div class="filter-row filter-row--wrap">
        <span class="filter-label">筛选</span>
        <el-select v-model="query.cinemaId" placeholder="全部影院" clearable style="width: 200px" @change="loadSchedules">
          <el-option v-for="c in cinemas" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="query.movieId" placeholder="全部影片" clearable filterable style="width: 200px" @change="loadSchedules">
          <el-option v-for="m in movies" :key="m.id" :label="m.name" :value="m.id" />
        </el-select>
        <el-select v-model="timeRange" placeholder="全部时段" style="width: 140px">
          <el-option label="全部时段" value="all" />
          <el-option label="上午（12点前）" value="morning" />
          <el-option label="下午（12-18点）" value="afternoon" />
          <el-option label="晚间（18点后）" value="night" />
        </el-select>
        <el-select v-model="priceSort" placeholder="默认排序" style="width: 140px">
          <el-option label="默认排序" value="default" />
          <el-option label="价格从低到高" value="asc" />
          <el-option label="价格从高到低" value="desc" />
        </el-select>
        <el-button plain @click="reset">重置</el-button>
      </div>
    </section>

    <div class="result-bar">
      <span class="ui-text-muted">共 <b class="ui-text-accent ui-tabular">{{ visibleSchedules.length }}</b> 场可售场次</span>
      <span class="ui-text-dim">时段 / 价格筛选与排序在当前结果内完成</span>
    </div>

    <LoadingSkeleton v-if="loading" type="list" :rows="4" />

    <div v-else-if="visibleSchedules.length" class="schedule-list">
      <article v-for="item in visibleSchedules" :key="item.id" class="schedule-card ui-surface ui-hover-lift">
        <div class="sc-poster">
          <AppImage :src="item.posterUrl" :alt="item.movieName" ratio="3 / 4" />
        </div>
        <div class="sc-main">
          <div class="sc-title-row">
            <h3 class="ui-ellipsis-1">{{ item.movieName }}</h3>
            <el-tag size="small" round effect="dark" :type="item.status === 1 ? 'success' : 'info'">{{ statusText(item.status) }}</el-tag>
          </div>
          <p class="sc-place ui-ellipsis-1">{{ item.cinemaName }} · {{ item.hallName }} · {{ item.seatType || '普通厅' }}</p>
          <div class="sc-meta">
            <span class="sc-time ui-tabular">{{ dateTime(item.startTime) }}</span>
            <span class="ui-text-dim">开场 · {{ duration(item.duration) }} · 余票 {{ item.availableSeats }}/{{ item.totalSeats }}</span>
          </div>
        </div>
        <div class="sc-side">
          <div class="sc-price ui-tabular">{{ amount(item.price) }}</div>
          <el-button type="primary" class="ui-btn-md btn-price" :disabled="item.status !== 1 || item.availableSeats <= 0"
            @click="goSeatSelect(item.id)">
            {{ item.status === 1 && item.availableSeats > 0 ? '选座购票' : '不可购票' }}
          </el-button>
        </div>
      </article>
    </div>

    <EmptyState v-else type="empty" title="暂无符合条件的场次" description="试试切换日期、清空筛选条件或刷新重试"
      retry-text="刷新场次" @retry="loadSchedules" />
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getCinemas, getSchedules } from '@/api/order'
import { getMovies } from '@/api/movie'
import PageHeader from '@/components/PageHeader.vue'
import AppImage from '@/components/AppImage.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingSkeleton from '@/components/LoadingSkeleton.vue'
import { amount, dateTime, duration } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const cinemas = ref([])
const movies = ref([])
const schedules = ref([])
const timeRange = ref('all')
const priceSort = ref('default')

const query = reactive({
  movieId: route.query.movieId ? Number(route.query.movieId) : null,
  cinemaId: route.query.cinemaId ? Number(route.query.cinemaId) : null,
  date: null,
  status: 1
})

const WEEK = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
const dateChips = computed(() => {
  const list = []
  const base = new Date()
  base.setHours(0, 0, 0, 0)
  for (let i = 0; i < 7; i++) {
    const d = new Date(base.getTime() + i * 86400000)
    const value = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
    list.push({ value, label: i === 0 ? '今天' : i === 1 ? '明天' : `${d.getMonth() + 1}/${d.getDate()}`, week: WEEK[d.getDay()] })
  }
  return list
})

function statusText(status) {
  return { 1: '售票中', 2: '已开场', 3: '已结束', 4: '已取消' }[status] || '未知'
}

function inTimeRange(value) {
  if (timeRange.value === 'all' || !value) return true
  const hour = Number(String(value).replace('T', ' ').slice(11, 13))
  if (timeRange.value === 'morning') return hour < 12
  if (timeRange.value === 'afternoon') return hour >= 12 && hour < 18
  return hour >= 18
}

const visibleSchedules = computed(() => {
  let list = (schedules.value || []).filter(inTimeRange)
  if (priceSort.value === 'asc') list = [...list].sort((a, b) => Number(a.price) - Number(b.price))
  if (priceSort.value === 'desc') list = [...list].sort((a, b) => Number(b.price) - Number(a.price))
  return list
})

function pickDate(value) {
  query.date = value
  loadSchedules()
}

async function loadSchedules() {
  loading.value = true
  try {
    schedules.value = await getSchedules({
      movieId: query.movieId || undefined,
      cinemaId: query.cinemaId || undefined,
      date: query.date || undefined,
      status: query.status
    })
  } catch (e) {
    schedules.value = []
  } finally {
    loading.value = false
  }
}

function reset() {
  query.movieId = null
  query.cinemaId = null
  query.date = null
  timeRange.value = 'all'
  priceSort.value = 'default'
  loadSchedules()
}

function goSeatSelect(scheduleId) {
  router.push(`/seat-select/${scheduleId}`)
}

onMounted(async () => {
  // 三个现有接口并发，失败不影响主流程
  await Promise.all([
    getCinemas().then(v => { cinemas.value = v || [] }).catch(() => {}),
    getMovies({ pageNum: 1, pageSize: 100 }).then(v => { movies.value = v?.records || [] }).catch(() => {}),
    loadSchedules()
  ])
})
</script>

<style scoped>
.showtimes-page { padding-bottom: var(--space-5); }
.filter-panel { padding: var(--space-4) var(--space-5); margin-bottom: var(--space-4); }
.filter-row { display: flex; align-items: center; gap: var(--space-3); }
.filter-row + .filter-row { margin-top: var(--space-4); padding-top: var(--space-4); border-top: 1px solid var(--ui-border); }
.filter-row--wrap { flex-wrap: wrap; }
.filter-label { flex: 0 0 40px; font-size: var(--font-sm); color: var(--ui-dim); }
.date-chips { display: flex; gap: var(--space-2); overflow-x: auto; padding-bottom: 2px; }
.chip {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  flex: 0 0 auto;
  min-width: 60px;
  padding: 7px 12px;
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-sm);
  background: var(--ui-surface-2);
  color: var(--ui-muted);
  cursor: pointer;
  transition: all 0.2s;
}
.chip b { font-size: var(--font-sm); font-weight: 700; }
.chip small { font-size: 10px; color: var(--ui-dim); }
.chip:hover { border-color: var(--ui-primary); }
.chip.is-active { background: var(--color-primary); border-color: var(--color-primary); color: #FFFFFF; }
.chip.is-active small { color: rgba(255, 255, 255, 0.8); }
.result-bar { display: flex; justify-content: space-between; gap: var(--space-3); font-size: var(--font-xs); margin-bottom: var(--space-3); }
.schedule-list { display: flex; flex-direction: column; gap: var(--space-3); }
.schedule-card { display: flex; align-items: center; gap: var(--space-4); padding: var(--space-3) var(--space-4); }
.sc-poster { width: 64px; flex: 0 0 64px; border-radius: var(--radius-sm); overflow: hidden; }
.sc-main { flex: 1; min-width: 0; }
.sc-title-row { display: flex; align-items: center; gap: var(--space-2); }
.sc-title-row h3 { margin: 0; font-size: var(--font-md); font-weight: 700; color: var(--ui-text); }
.sc-place { margin: 6px 0; font-size: var(--font-sm); color: var(--ui-muted); }
.sc-meta { display: flex; align-items: baseline; gap: var(--space-2); flex-wrap: wrap; font-size: var(--font-xs); }
.sc-time { font-weight: 700; color: var(--ui-accent); }
.sc-side { flex: 0 0 auto; display: flex; align-items: center; gap: var(--space-4); }
.sc-price { font-size: var(--font-lg); font-weight: 800; color: var(--ui-primary); }

@media (max-width: 768px) {
  .filter-panel { padding: var(--space-4); }
  .schedule-card { flex-wrap: wrap; gap: var(--space-3); }
  .sc-side { width: 100%; justify-content: space-between; }
  .result-bar .ui-text-dim { display: none; }
}
</style>
