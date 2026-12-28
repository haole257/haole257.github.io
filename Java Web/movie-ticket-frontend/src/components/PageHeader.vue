<template>
  <header class="page-header">
    <div class="ph-left">
      <button v-if="back" type="button" class="ph-back" :aria-label="backText" @click="handleBack">
        <el-icon><ArrowLeft /></el-icon><span>{{ backText }}</span>
      </button>
      <div class="ph-text">
        <h1 class="ph-title">{{ title }}</h1>
        <p v-if="description" class="ph-desc ui-ellipsis-2">{{ description }}</p>
      </div>
    </div>
    <div class="ph-right"><slot /></div>
  </header>
</template>

<script setup>
import { useRouter } from 'vue-router'

const props = defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  back: { type: Boolean, default: true },
  backText: { type: String, default: '返回' },
  fallback: { type: String, default: '/' }
})

const router = useRouter()

function handleBack() {
  if (window.history.length > 1) router.back()
  else router.push(props.fallback)
}
</script>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-4);
}
.ph-left { display: flex; align-items: center; gap: var(--space-3); min-width: 0; }
.ph-back {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex: 0 0 auto;
  padding: 6px 12px;
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-pill);
  background: var(--ui-surface);
  color: var(--ui-muted);
  font-size: var(--font-sm);
  cursor: pointer;
  transition: color 0.2s, border-color 0.2s;
}
.ph-back:hover { color: var(--ui-primary); border-color: var(--ui-primary); }
.ph-text { min-width: 0; }
.ph-title { margin: 0; font-size: var(--font-xl); font-weight: 800; letter-spacing: 0.5px; color: var(--ui-text); }
.ph-desc { margin: 4px 0 0; font-size: var(--font-sm); color: var(--ui-muted); }
.ph-right { flex: 0 0 auto; display: flex; align-items: center; gap: var(--space-2); }

@media (max-width: 768px) {
  .ph-title { font-size: var(--font-lg); }
  .ph-back span { display: none; }
  .ph-back { padding: 8px; }
}
</style>
