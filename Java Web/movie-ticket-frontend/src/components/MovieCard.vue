<template>
  <article class="movie-card ui-hover-lift" :class="{ 'is-compact': compact }" @click="emit('click', movie)">
    <div class="mc-poster">
      <AppImage :src="movie.posterUrl" :alt="movie.name" ratio="3 / 4" />
      <span class="mc-status" :class="`is-${movie.status}`">{{ movieStatusText(movie.status) }}</span>
      <span v-if="movie.hot === 1" class="mc-hot">HOT</span>
      <div class="mc-overlay">
        <el-button type="danger" size="small" class="ui-btn-sm" @click.stop="emit('buy', movie)">选座购票</el-button>
      </div>
    </div>

    <div class="mc-body">
      <h3 class="mc-title ui-ellipsis-1" :title="movie.name">{{ movie.name }}</h3>
      <div class="mc-rating">
        <RatingStars :score="movie.score" :size="13" />
        <span class="mc-score ui-tabular">{{ Number(movie.score || 0).toFixed(1) || '暂无' }}</span>
      </div>
      <p class="mc-meta ui-ellipsis-1">{{ categoryName }} · {{ duration(movie.duration) }}</p>
      <p class="mc-meta ui-ellipsis-1">上映 {{ date(movie.releaseDate) }}</p>
      <div v-if="!compact" class="mc-actions">
        <el-button link class="mc-link" @click.stop="emit('click', movie)">详情</el-button>
        <el-button type="danger" plain size="small" class="ui-btn-sm" @click.stop="emit('buy', movie)">购票</el-button>
      </div>
    </div>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import AppImage from '@/components/AppImage.vue'
import RatingStars from '@/components/RatingStars.vue'
import { date, duration, movieStatusText } from '@/utils/format'

const props = defineProps({
  movie: { type: Object, required: true },
  compact: { type: Boolean, default: false },
  categories: { type: Array, default: () => [] }
})

const emit = defineEmits(['click', 'buy'])

const categoryName = computed(() =>
  props.categories.find(c => c.id === props.movie.categoryId)?.name || '电影'
)
</script>

<style scoped>
.movie-card {
  background: var(--ui-surface);
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-md);
  overflow: hidden;
  cursor: pointer;
}

.mc-poster { position: relative; }
.mc-poster :deep(.app-image) { border-radius: 0; }

.mc-status {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 2px 8px;
  font-size: 11px;
  border-radius: var(--radius-sm);
  background: rgba(15, 23, 42, 0.78);
  color: var(--ui-text);
  backdrop-filter: blur(6px);
}

.mc-status.is-1 { background: rgba(79, 70, 229, 0.88); }
.mc-status.is-0 { background: rgba(56, 189, 248, 0.88); }

.mc-hot {
  position: absolute;
  top: 10px;
  right: 10px;
  padding: 2px 7px;
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 1px;
  border-radius: var(--radius-sm);
  background: var(--ui-accent);
  color: #0F172A;
}

.mc-overlay {
  position: absolute;
  inset: auto 0 0 0;
  display: flex;
  justify-content: center;
  padding: 12px;
  background: linear-gradient(transparent, rgba(15, 23, 42, 0.88));
  opacity: 0;
  transition: opacity 0.22s ease;
}

.movie-card:hover .mc-overlay { opacity: 1; }

.mc-body { padding: 12px 14px 14px; }
.mc-title { margin: 0 0 8px; font-size: var(--font-md); font-weight: 700; color: var(--ui-text); }
.mc-rating { display: flex; align-items: center; gap: 8px; }
.mc-score { font-size: var(--font-sm); font-weight: 700; color: var(--ui-accent); }
.mc-meta { margin: 6px 0 0; font-size: var(--font-xs); color: var(--ui-dim); }
.mc-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--ui-border);
}
.mc-link { color: var(--ui-muted); }
.mc-link:hover { color: var(--ui-primary); }

@media (max-width: 576px) {
  .mc-body { padding: 10px; }
  .mc-title { font-size: var(--font-base); }
  .mc-overlay { display: none; }
}
</style>
