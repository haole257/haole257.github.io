<template>
  <div class="page-container home-page">
    <!-- 轮播 Hero + 公告 -->
    <section class="hero" @mouseenter="pauseCarousel" @mouseleave="startCarousel">
      <div
        v-for="(m, i) in heroes"
        :key="m.id"
        class="hero-slide"
        :class="{ 'is-active': activeSlide === i }"
        :style="{ backgroundImage: `url(${m.posterUrl})` }"
      >
        <div class="hero-poster">
          <AppImage :src="m.posterUrl" :alt="m.name" ratio="auto" radius="0" />
        </div>
        <div class="hero-shade" />
        <div class="hero-content">
          <span class="hero-eyebrow">正在热映 · 高分推荐</span>
          <h1 class="hero-title">{{ m.name }}</h1>
          <div class="hero-rating">
            <RatingStars :score="m.score" :size="16" />
            <b>{{ Number(m.score || 0).toFixed(1) }}</b>
            <span>{{ duration(m.duration) }} · {{ date(m.releaseDate) }} 上映</span>
          </div>
          <p class="hero-desc ui-ellipsis-2">{{ m.description || '好电影，不错过每一场' }}</p>
          <div class="hero-actions">
            <el-button type="primary" class="ui-btn-lg btn-price" @click="goBuy(m)">立即购票</el-button>
            <el-button class="ui-btn-lg hero-ghost" @click="goDetail(m.id)">影片详情</el-button>
          </div>
        </div>
      </div>

      <div v-if="!heroes.length && !heroLoading" class="hero-empty">
        <h1>好电影，不错过每一场</h1>
        <p>在线选座 · 实时锁座 · 电子票扫码入场</p>
      </div>

      <button v-if="heroes.length > 1" class="hero-arrow is-prev" aria-label="上一张" @click="prevSlide">‹</button>
      <button v-if="heroes.length > 1" class="hero-arrow is-next" aria-label="下一张" @click="nextSlide">›</button>
      <div v-if="heroes.length > 1" class="hero-dots">
        <span
          v-for="(m, i) in heroes"
          :key="m.id"
          :class="{ 'is-active': activeSlide === i }"
          @click="activeSlide = i"
        />
      </div>
    </section>

    <div v-if="noticeVisible" class="notice-bar">
      <el-icon><Bell /></el-icon>
      <span class="notice-label">公告</span>
      <span class="notice-text ui-ellipsis-1">{{ notices[0] }}</span>
      <el-icon class="notice-close" @click="noticeVisible = false"><Close /></el-icon>
    </div>

    <!-- 分类筛选 -->
    <section class="ui-section filter-panel ui-surface">
      <div class="chip-row">
        <span class="chip-label">分类</span>
        <span
          v-for="c in [{ id: null, name: '全部' }, ...categories]"
          :key="c.id ?? 'all'"
          class="chip"
          :class="{ 'is-active': query.categoryId === c.id }"
          @click="pickCategory(c.id)"
        >{{ c.name }}</span>
      </div>
      <el-form :inline="true" :model="query" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="片名">
          <el-input v-model="query.name" placeholder="输入片名搜索" clearable style="width: 180px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="待上映" :value="0" />
            <el-option label="热映中" :value="1" />
            <el-option label="已下映" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="评分">
          <el-select v-model="query.minScore" placeholder="不限" clearable style="width: 130px">
            <el-option label="8.0 分以上" :value="8" />
            <el-option label="8.5 分以上" :value="8.5" />
            <el-option label="9.0 分以上" :value="9" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-select v-model="query.sortBy" style="width: 130px">
            <el-option label="按评分" value="score" />
            <el-option label="按热度" value="hot" />
            <el-option label="按上映日期" value="releaseDate" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </section>

    <!-- 热门电影 -->
    <section class="ui-section">
      <div class="ui-section-head">
        <h2 class="ui-section-title">热门电影</h2>
        <span class="ui-section-sub">按热度排序 · 实时热映</span>
        <span class="ui-link-more" @click="router.push('/showtimes')">查看全部场次 →</span>
      </div>
      <LoadingSkeleton v-if="sections.hot.loading" type="card" :count="4" />
      <EmptyState v-else-if="sections.hot.error" type="error" description="热门电影加载失败" retry-text="重新加载" @retry="loadSection('hot')" />
      <EmptyState v-else-if="!sections.hot.items.length" description="暂无热映电影" />
      <div v-else class="movie-grid">
        <MovieCard
          v-for="m in sections.hot.items"
          :key="m.id"
          :movie="m"
          :categories="categories"
          @click="goDetail(m.id)"
          @buy="goBuy"
        />
      </div>
    </section>

    <!-- 即将上映 -->
    <section class="ui-section">
      <div class="ui-section-head">
        <h2 class="ui-section-title">即将上映</h2>
        <span class="ui-section-sub">提前锁定想看的那一部</span>
      </div>
      <LoadingSkeleton v-if="sections.upcoming.loading" type="card" :count="4" />
      <EmptyState v-else-if="sections.upcoming.error" type="error" description="即将上映加载失败" retry-text="重新加载" @retry="loadSection('upcoming')" />
      <EmptyState v-else-if="!sections.upcoming.items.length" description="暂无待上映电影" />
      <div v-else class="movie-grid">
        <MovieCard
          v-for="m in sections.upcoming.items"
          :key="m.id"
          :movie="m"
          :categories="categories"
          compact
          @click="goDetail(m.id)"
          @buy="goBuy"
        />
      </div>
    </section>

    <!-- 高分榜 + 影院推荐 -->
    <section class="ui-section two-col">
      <div class="col-card ui-surface">
        <div class="ui-section-head">
          <h2 class="ui-section-title">高分电影榜</h2>
          <span class="ui-section-sub">8.5 分以上</span>
        </div>
        <LoadingSkeleton v-if="sections.top.loading" type="list" :rows="5" />
        <EmptyState v-else-if="!sections.top.items.length" description="暂无高分电影" />
        <div v-else class="rank-list">
          <div v-for="(m, i) in sections.top.items" :key="m.id" class="rank-item" @click="goDetail(m.id)">
            <span class="rank-no" :class="{ 'is-top': i < 3 }">{{ i + 1 }}</span>
            <div class="rank-info">
              <span class="rank-name ui-ellipsis-1">{{ m.name }}</span>
              <span class="rank-meta ui-ellipsis-1">{{ date(m.releaseDate) }} · {{ duration(m.duration) }}</span>
            </div>
            <RatingStars :score="m.score" :size="12" />
            <b class="rank-score ui-tabular">{{ Number(m.score || 0).toFixed(1) }}</b>
          </div>
        </div>
      </div>

      <div class="col-card ui-surface">
        <div class="ui-section-head">
          <h2 class="ui-section-title">影院推荐</h2>
          <span class="ui-section-sub">附近营业中影院</span>
        </div>
        <LoadingSkeleton v-if="cinemaLoading" type="list" :rows="3" />
        <EmptyState v-else-if="cinemaError" type="error" description="影院列表加载失败" retry-text="重新加载" @retry="loadCinemas" />
        <EmptyState v-else-if="!cinemas.length" description="暂无营业影院" />
        <div v-else class="cinema-list">
          <div v-for="c in cinemas" :key="c.id" class="cinema-item" @click="goCinema(c.id)">
            <div class="cinema-icon"><el-icon :size="20"><Location /></el-icon></div>
            <div class="cinema-info">
              <span class="cinema-name ui-ellipsis-1">{{ c.name }}</span>
              <span class="cinema-addr ui-ellipsis-1">{{ c.address }}</span>
              <span class="cinema-phone ui-ellipsis-1">{{ c.phone }}</span>
            </div>
            <el-icon class="cinema-arrow"><ArrowRight /></el-icon>
          </div>
        </div>
      </div>
    </section>

    <!-- 全部电影（保留原有分页查询逻辑） -->
    <section class="ui-section">
      <div class="ui-section-head">
        <h2 class="ui-section-title">全部电影</h2>
        <span class="ui-section-sub">共 {{ total }} 部</span>
      </div>
      <LoadingSkeleton v-if="loading" type="card" :count="8" />
      <EmptyState v-else-if="movies.length === 0" description="没有符合条件的电影" retry-text="重置筛选" @retry="resetQuery" />
      <div v-else class="movie-grid">
        <MovieCard
          v-for="m in movies"
          :key="m.id"
          :movie="m"
          :categories="categories"
          @click="goDetail(m.id)"
          @buy="goBuy"
        />
      </div>
      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[8, 12, 20]"
          layout="total, sizes, prev, pager, next"
          @size-change="loadMovies"
          @current-change="loadMovies"
        />
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { getMovies } from '@/api/movie'
import { getCinemas } from '@/api/cinema'
import AppImage from '@/components/AppImage.vue'
import MovieCard from '@/components/MovieCard.vue'
import RatingStars from '@/components/RatingStars.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingSkeleton from '@/components/LoadingSkeleton.vue'
import { date, duration } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const movies = ref([])
const total = ref(0)
const heroLoading = ref(true)
const heroes = ref([])
const activeSlide = ref(0)
const noticeVisible = ref(true)
const cinemaLoading = ref(false)
const cinemaError = ref(false)
const cinemas = ref([])
let carouselTimer = null

const query = reactive({
  pageNum: 1,
  pageSize: 8,
  name: '',
  categoryId: null,
  status: null,
  minScore: null,
  sortBy: 'score',
  ascending: false
})

const categories = [
  { id: 1, name: '动作' },
  { id: 2, name: '喜剧' },
  { id: 3, name: '科幻' },
  { id: 4, name: '爱情' },
  { id: 5, name: '悬疑' },
  { id: 6, name: '动画' },
  { id: 7, name: '剧情' }
]

// 公告为静态占位，M4 接入 /api/notices 后替换
const notices = ['关于线上选座与退票规则的说明：提交订单后座位将锁定 15 分钟，请在支付截止时间前完成支付。']

const SECTION_PARAMS = {
  hot: { pageNum: 1, pageSize: 8, status: 1, sortBy: 'hot' },
  upcoming: { pageNum: 1, pageSize: 6, status: 0, sortBy: 'releaseDate', ascending: true },
  top: { pageNum: 1, pageSize: 5, minScore: 8.5, sortBy: 'score' }
}

const sections = reactive({
  hot: { items: [], loading: true, error: false },
  upcoming: { items: [], loading: true, error: false },
  top: { items: [], loading: true, error: false }
})

async function loadSection(key) {
  const sec = sections[key]
  sec.loading = true
  sec.error = false
  try {
    const data = await getMovies(SECTION_PARAMS[key])
    sec.items = data.records || []
  } catch (e) {
    sec.error = true
  } finally {
    sec.loading = false
  }
}

async function loadHeroes() {
  heroLoading.value = true
  try {
    const data = await getMovies({ pageNum: 1, pageSize: 4, status: 1, sortBy: 'score' })
    heroes.value = data.records || []
  } catch (e) {
    heroes.value = []
  } finally {
    heroLoading.value = false
  }
}

async function loadCinemas() {
  cinemaLoading.value = true
  cinemaError.value = false
  try {
    cinemas.value = (await getCinemas()) || []
  } catch (e) {
    cinemaError.value = true
  } finally {
    cinemaLoading.value = false
  }
}

async function loadMovies() {
  loading.value = true
  try {
    const data = await getMovies(query)
    movies.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    // 错误信息已由 Axios 响应拦截器统一提示
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadMovies()
}

function pickCategory(id) {
  query.categoryId = id
  handleSearch()
}

function resetQuery() {
  Object.assign(query, {
    pageNum: 1, name: '', categoryId: null, status: null, minScore: null, sortBy: 'score'
  })
  loadMovies()
}

function goDetail(id) {
  router.push(`/movies/${id}`)
}

function goBuy(m) {
  router.push(`/showtimes?movieId=${m.id}`)
}

function goCinema(id) {
  router.push(`/showtimes?cinemaId=${id}`)
}

function prevSlide() {
  activeSlide.value = (activeSlide.value - 1 + heroes.value.length) % heroes.value.length
}

function nextSlide() {
  activeSlide.value = (activeSlide.value + 1) % heroes.value.length
}

function startCarousel() {
  pauseCarousel()
  if (heroes.value.length > 1) {
    carouselTimer = setInterval(nextSlide, 5000)
  }
}

function pauseCarousel() {
  if (carouselTimer) clearInterval(carouselTimer)
  carouselTimer = null
}

onMounted(async () => {
  await Promise.all([loadHeroes(), loadCinemas(), loadMovies(), ...Object.keys(sections).map(loadSection)])
  startCarousel()
})

onBeforeUnmount(pauseCarousel)
</script>

<style scoped>
.home-page { padding-top: 4px; }

/* 轮播 */
.hero {
  position: relative;
  height: 380px;
  border-radius: var(--radius-lg);
  overflow: hidden;
  margin-bottom: var(--space-4);
  background: var(--brand-gradient);
  border: 1px solid var(--ui-border);
}

.hero-slide {
  position: absolute;
  inset: 0;
  opacity: 0;
  transform: scale(1.04);
  transition: opacity 0.7s ease, transform 6s ease;
}

.hero-slide.is-active { opacity: 1; transform: scale(1); }

/* 右侧海报：资源缺失时由 AppImage 显示占位图，不会出现空白或裂图 */
.hero-poster {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  width: 48%;
  z-index: 0;
}

.hero-poster :deep(.app-image) { height: 100%; }
.hero-poster :deep(.app-image img) { object-position: center 20%; }

.hero-shade {
  position: absolute;
  inset: 0;
  z-index: 1;
  background: linear-gradient(90deg, rgba(15, 23, 42, 0.97) 0%, rgba(15, 23, 42, 0.86) 38%, rgba(15, 23, 42, 0.32) 72%, rgba(15, 23, 42, 0.15) 100%),
              linear-gradient(0deg, rgba(15, 23, 42, 0.8), transparent 55%);
}

.hero-content {
  position: relative;
  z-index: 2;
  height: 100%;
  max-width: 560px;
  padding: 44px 48px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  color: var(--text-primary);
}

.hero-eyebrow { font-size: var(--font-xs); letter-spacing: 2px; color: var(--ui-primary); font-weight: 700; }
.hero-title { margin: 10px 0 12px; font-size: var(--font-2xl); font-weight: 800; letter-spacing: 1px; }
.hero-rating { display: flex; align-items: center; gap: 10px; font-size: var(--font-sm); color: var(--text-secondary); }
.hero-rating b { color: var(--ui-accent); font-size: var(--font-md); }
.hero-desc { margin: 14px 0 22px; font-size: var(--font-base); line-height: 1.8; color: var(--text-secondary); max-width: 460px; }
.hero-actions { display: flex; gap: 12px; }
.hero-ghost { background: rgba(255, 255, 255, 0.1); border-color: rgba(255, 255, 255, 0.28); color: var(--text-primary); }
.hero-empty { position: absolute; inset: 0; display: flex; flex-direction: column; justify-content: center; padding: 48px; color: var(--text-primary); }
.hero-empty h1 { margin: 0 0 8px; font-size: 30px; }
.hero-empty p { margin: 0; color: var(--text-secondary); }

.hero-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  z-index: 3;
  width: 38px;
  height: 38px;
  border: none;
  border-radius: 50%;
  background: rgba(15, 23, 42, 0.55);
  color: var(--text-primary);
  font-size: 26px;
  line-height: 1;
  cursor: pointer;
  backdrop-filter: blur(6px);
}
.hero-arrow:hover { background: var(--ui-primary); }
.hero-arrow.is-prev { left: 14px; }
.hero-arrow.is-next { right: 14px; }
.hero-dots { position: absolute; right: 28px; bottom: 22px; z-index: 3; display: flex; gap: 8px; }
.hero-dots span { width: 8px; height: 8px; border-radius: 50%; background: rgba(255, 255, 255, 0.4); cursor: pointer; }
.hero-dots span.is-active { width: 22px; border-radius: 4px; background: var(--ui-primary); }

.notice-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  margin-bottom: var(--space-5);
  background: var(--ui-surface);
  border: 1px solid var(--ui-border);
  border-left: 3px solid var(--ui-primary);
  border-radius: var(--radius-sm);
  font-size: var(--font-sm);
  color: var(--ui-muted);
}
.notice-label { flex: 0 0 auto; font-weight: 700; color: var(--ui-primary); }
.notice-text { flex: 1; }
.notice-close { cursor: pointer; }
.notice-close:hover { color: var(--ui-text); }

/* 筛选 */
.filter-panel { padding: 18px 20px; }
.chip-row { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 14px; }
.chip-label { font-size: var(--font-sm); color: var(--ui-dim); margin-right: 4px; }
.chip {
  padding: 5px 14px;
  font-size: var(--font-sm);
  color: var(--ui-muted);
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-pill);
  cursor: pointer;
  transition: all 0.18s ease;
}
.chip:hover { color: var(--ui-text); border-color: var(--ui-primary); }
.chip.is-active { background: var(--color-primary); border-color: var(--color-primary); color: #FFFFFF; }
.filter-form { margin-bottom: -18px; }
.filter-form :deep(.el-form-item__label) { color: var(--ui-muted); }

/* 网格 */
.movie-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(190px, 1fr)); gap: 18px; }

/* 两栏 */
.two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; }
.col-card { padding: 20px; }
.rank-list, .cinema-list { display: flex; flex-direction: column; }
.rank-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 4px;
  border-bottom: 1px solid var(--ui-border);
  cursor: pointer;
}
.rank-item:last-child, .cinema-item:last-child { border-bottom: none; }
.rank-item:hover .rank-name { color: var(--ui-primary); }
.rank-no {
  flex: 0 0 24px;
  height: 24px;
  line-height: 24px;
  text-align: center;
  font-size: var(--font-xs);
  font-weight: 800;
  border-radius: var(--radius-sm);
  background: var(--ui-surface-2);
  color: var(--ui-dim);
}
.rank-no.is-top { background: var(--color-price); color: #1E293B; }
.rank-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.rank-name { font-size: var(--font-base); font-weight: 600; color: var(--ui-text); }
.rank-meta { font-size: var(--font-xs); color: var(--ui-dim); }
.rank-score { color: var(--ui-accent); font-size: var(--font-sm); }

.cinema-item { display: flex; align-items: center; gap: 12px; padding: 12px 4px; border-bottom: 1px solid var(--ui-border); cursor: pointer; }
.cinema-item:hover .cinema-name { color: var(--ui-primary); }
.cinema-icon {
  flex: 0 0 40px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-sm);
  background: rgba(79, 70, 229, 0.14);
  color: var(--ui-primary);
}
.cinema-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.cinema-name { font-size: var(--font-base); font-weight: 600; color: var(--ui-text); }
.cinema-addr, .cinema-phone { font-size: var(--font-xs); color: var(--ui-dim); }
.cinema-arrow { color: var(--ui-dim); }

.pagination-wrap { display: flex; justify-content: center; margin-top: var(--space-5); }

@media (max-width: 992px) {
  .two-col { grid-template-columns: 1fr; }
  .movie-grid { grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); }
}

@media (max-width: 768px) {
  .hero { height: 300px; border-radius: var(--radius-md); }
  .hero-poster { width: 100%; opacity: 0.45; }
  .hero-content { padding: 28px 24px; max-width: 100%; }
  .hero-title { font-size: 26px; }
  .hero-desc { display: none; }
  .hero-dots { right: 16px; bottom: 14px; }
  .movie-grid { grid-template-columns: repeat(2, 1fr); gap: 12px; }
  .filter-panel { padding: 14px; }
}
</style>
