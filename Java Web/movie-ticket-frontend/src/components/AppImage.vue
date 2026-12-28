<template>
  <div class="app-image" :class="{ 'is-failed': failed, 'is-loaded': loaded }" :style="wrapStyle">
    <img
      v-if="src && !failed"
      :src="src"
      :alt="alt"
      :style="{ objectFit: fit }"
      loading="lazy"
      @load="loaded = true"
      @error="onError"
    />
    <div v-else class="app-image__placeholder">
      <el-icon :size="28"><Picture /></el-icon>
      <span class="app-image__alt ui-ellipsis-2">{{ alt || '暂无图片' }}</span>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  src: { type: String, default: '' },
  alt: { type: String, default: '' },
  ratio: { type: String, default: '3 / 4' },
  fit: { type: String, default: 'cover' },
  radius: { type: String, default: 'var(--radius-sm)' }
})

const emit = defineEmits(['error'])
const failed = ref(false)
const loaded = ref(false)

watch(() => props.src, () => {
  failed.value = false
  loaded.value = false
})

const wrapStyle = computed(() => ({
  aspectRatio: props.ratio,
  borderRadius: props.radius
}))

function onError() {
  failed.value = true
  emit('error', props.src)
}
</script>

<style scoped>
.app-image {
  position: relative;
  width: 100%;
  overflow: hidden;
  background: linear-gradient(160deg, var(--ui-surface-2), var(--ui-surface-3));
}

.app-image img {
  display: block;
  width: 100%;
  height: 100%;
  opacity: 0;
  transition: opacity 0.3s ease, transform 0.4s ease;
}

.app-image.is-loaded img { opacity: 1; }
.app-image:hover img { transform: scale(1.05); }

.app-image__placeholder {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding: 12px;
  color: var(--ui-dim);
  text-align: center;
  background:
    radial-gradient(circle at 20% 20%, rgba(79, 70, 229, 0.12), transparent 55%),
    linear-gradient(160deg, var(--ui-surface-2), #0F172A);
}

.app-image__alt {
  width: 100%;
  font-size: var(--font-xs);
  line-height: 1.5;
  color: var(--ui-muted);
}
</style>
