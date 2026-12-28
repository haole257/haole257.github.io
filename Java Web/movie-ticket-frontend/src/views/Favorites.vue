<template>
  <div class="page-container favorites-page">
    <PageHeader title="我的收藏" description="收藏与想看的影片，随时回来购票">
      <el-button class="ui-btn-md" @click="router.push('/showtimes')">去购票</el-button>
    </PageHeader>

    <el-tabs v-model="activeTab" class="fav-tabs" @tab-change="handleTabChange">
      <el-tab-pane :label="favBadge ? `我的收藏（${favBadge}）` : '我的收藏'" name="favorites" />
      <el-tab-pane :label="wishBadge ? `想看（${wishBadge}）` : '想看'" name="wishes" />
    </el-tabs>

    <LoadingSkeleton v-if="loading && !list.length" type="card" :count="8" />
    <template v-else>
      <div v-if="list.length" class="fav-grid">
        <div v-for="item in list" :key="item.movieId" class="fav-item">
          <MovieCard :movie="toMovie(item)" @click="goDetail(item)" @buy="goShowtimes(item)" />
          <div class="fav-foot">
            <span class="ui-text-dim">
              {{ activeTab === 'favorites' ? '收藏于' : '想看标记于' }} {{ date(item.markTime || item.createTime) }}
            </span>
            <el-button
              link
              type="danger"
              :loading="removingId === item.movieId"
              @click="handleRemove(item)"
            >
              {{ activeTab === 'favorites' ? '取消收藏' : '取消想看' }}
            </el-button>
          </div>
        </div>
      </div>

      <EmptyState
        v-else
        type="empty"
        :title="activeTab === 'favorites' ? '还没有收藏任何影片' : '还没有想看的影片'"
        :description="activeTab === 'favorites' ? '在电影详情页点击「收藏」，喜欢的影片会出现在这里' : '在电影详情页点击「想看」，上映时更容易找到'"
        retry-text="去发现好片"
        @retry="router.push('/')"
      />

      <div v-if="total > pageSize" class="pager">
        <el-pagination
          background
          layout="prev, pager, next, total"
          :total="total"
          :current-page="pageNum"
          :page-size="pageSize"
          @current-change="onPageChange"
        />
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getFavorites, removeFavorite, getWishes, removeWish
} from '@/api/favorite'
import PageHeader from '@/components/PageHeader.vue'
import MovieCard from '@/components/MovieCard.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingSkeleton from '@/components/LoadingSkeleton.vue'
import { date } from '@/utils/format'

const router = useRouter()
const activeTab = ref('favorites')
const pageSize = 12
const pageNum = ref(1)
const total = ref(0)
const list = ref([])
const loading = ref(false)
const removingId = ref(null)
const favBadge = ref(0)
const wishBadge = ref(0)

function toMovie(item) {
  return {
    id: item.movieId,
    name: item.movieName,
    posterUrl: item.posterUrl,
    score: item.score,
    status: item.status,
    releaseDate: item.releaseDate,
    duration: item.duration,
    categoryId: item.categoryId,
    hot: item.hot
  }
}

async function loadList() {
  loading.value = true
  try {
    const fetcher = activeTab.value === 'favorites' ? getFavorites : getWishes
    const data = await fetcher({ pageNum: pageNum.value, pageSize })
    list.value = data?.records || []
    total.value = data?.total || 0
    if (activeTab.value === 'favorites') favBadge.value = total.value
    else wishBadge.value = total.value
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleTabChange() {
  pageNum.value = 1
  list.value = []
  loadList()
}

function onPageChange(page) {
  pageNum.value = page
  loadList()
}

function goDetail(item) {
  router.push(`/movies/${item.movieId}`)
}

function goShowtimes(item) {
  router.push({ path: '/showtimes', query: { movieId: item.movieId } })
}

async function handleRemove(item) {
  if (removingId.value !== null) return
  removingId.value = item.movieId
  const isFav = activeTab.value === 'favorites'
  try {
    if (isFav) await removeFavorite(item.movieId)
    else await removeWish(item.movieId)
    ElMessage.success(isFav ? '已取消收藏' : '已取消想看')
    if (list.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
    await loadList()
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    removingId.value = null
  }
}

onMounted(loadList)
</script>

<style scoped>
.favorites-page { padding-bottom: var(--space-5); }
.fav-tabs { margin-bottom: var(--space-2); }
.fav-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: var(--space-4);
}
.fav-item { display: flex; flex-direction: column; gap: var(--space-2); }
.fav-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  padding: 0 2px;
  font-size: 11px;
}
.pager { display: flex; justify-content: center; margin-top: var(--space-5); }

@media (max-width: 768px) {
  .fav-grid { grid-template-columns: repeat(2, 1fr); gap: var(--space-3); }
}
</style>
