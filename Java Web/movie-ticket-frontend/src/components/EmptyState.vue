<template>
  <div class="empty-state">
    <div class="es-icon">
      <el-icon :size="40">
        <component :is="iconMap[type] || iconMap.empty" />
      </el-icon>
    </div>
    <h3 class="es-title">{{ title || titleMap[type] || '暂无数据' }}</h3>
    <p v-if="description" class="es-desc">{{ description }}</p>
    <el-button v-if="retryText" type="danger" plain size="small" @click="emit('retry')">{{ retryText }}</el-button>
    <slot />
  </div>
</template>

<script setup>
const props = defineProps({
  type: { type: String, default: 'empty' },
  title: { type: String, default: '' },
  description: { type: String, default: '' },
  retryText: { type: String, default: '' }
})

const emit = defineEmits(['retry'])

const titleMap = {
  empty: '暂无数据',
  error: '网络开小差了',
  forbidden: '权限不足',
  expired: '登录已失效'
}

const iconMap = {
  empty: 'MessageBox',
  error: 'WarningFilled',
  forbidden: 'Lock',
  expired: 'Clock'
}
</script>

<style scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-3);
  padding: 48px 20px;
  text-align: center;
  color: var(--ui-muted);
  background: var(--ui-surface);
  border: 1px dashed var(--ui-border);
  border-radius: var(--radius-md);
}

.es-icon { color: var(--ui-dim); }
.es-title { margin: 0; font-size: var(--font-md); font-weight: 600; color: var(--ui-text); }
.es-desc { margin: 0; font-size: var(--font-sm); max-width: 420px; line-height: 1.7; }
</style>
