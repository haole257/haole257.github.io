<template>
  <div class="skeleton" :class="`is-${type}`">
    <template v-if="type === 'card'">
      <div v-for="i in count" :key="i" class="sk-card">
        <div class="sk-block sk-poster" />
        <div class="sk-line" style="width: 72%" />
        <div class="sk-line" style="width: 45%" />
      </div>
    </template>
    <template v-else-if="type === 'list'">
      <div v-for="i in (rows || count)" :key="i" class="sk-row">
        <div class="sk-block sk-avatar" />
        <div class="sk-line" style="width: 35%" />
        <div class="sk-line" style="width: 18%" />
      </div>
    </template>
    <template v-else>
      <div class="sk-detail">
        <div class="sk-block sk-cover" />
        <div class="sk-detail-body">
          <div v-for="i in (rows || 5)" :key="i" class="sk-line" :style="{ width: `${90 - i * 8}%` }" />
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
defineProps({
  type: { type: String, default: 'card' },
  count: { type: Number, default: 8 },
  rows: { type: Number, default: 0 }
})
</script>

<style scoped>
.skeleton { width: 100%; }
.sk-block, .sk-line {
  background: linear-gradient(90deg, var(--ui-surface-2) 25%, var(--ui-surface-3) 50%, var(--ui-surface-2) 75%);
  background-size: 200% 100%;
  animation: sk-shine 1.4s ease infinite;
  border-radius: var(--radius-sm);
}
.sk-line { height: 12px; margin: 10px 0; }
.sk-poster { aspect-ratio: 3 / 4; border-radius: 0; }
.sk-avatar { width: 40px; height: 40px; flex: 0 0 40px; border-radius: 50%; }
.sk-cover { width: 220px; aspect-ratio: 3 / 4; flex: 0 0 220px; }

.is-card { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 18px; }
.sk-card { background: var(--ui-surface); border: 1px solid var(--ui-border); border-radius: var(--radius-md); overflow: hidden; }
.sk-card .sk-line { margin: 10px 12px; }
.sk-card .sk-line:last-child { margin-bottom: 16px; }
.sk-row { display: flex; align-items: center; gap: 16px; padding: 10px 0; border-bottom: 1px solid var(--ui-border); }
.sk-row .sk-line { margin: 0; }
.sk-detail { display: flex; gap: 24px; }
.sk-detail-body { flex: 1; }

@keyframes sk-shine {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

@media (max-width: 576px) {
  .is-card { grid-template-columns: repeat(2, 1fr); gap: 10px; }
  .sk-cover { width: 120px; flex-basis: 120px; }
}
</style>
