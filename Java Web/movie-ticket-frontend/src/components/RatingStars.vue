<template>
  <div class="rating-stars" :class="{ 'is-interactive': !readonly }">
    <div class="rs-track" :style="{ fontSize: `${size}px` }">
      <span class="rs-base">★★★★★</span>
      <span class="rs-fill" :style="{ width: `${percent}%` }">★★★★★</span>
      <span
        v-if="!readonly"
        v-for="i in max"
        :key="i"
        class="rs-hit"
        :style="{ width: `${100 / max}%`, left: `${(i - 1) * 100 / max}%` }"
        @click="pick(i)"
      />
    </div>
    <span v-if="showScore" class="rs-score ui-tabular">{{ displayScore }}</span>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  /** 评价星级 1-5（可交互模式使用） */
  modelValue: { type: Number, default: 0 },
  /** 电影综合评分 0-10（只读展示时自动换算为 5 星） */
  score: { type: Number, default: null },
  max: { type: Number, default: 5 },
  readonly: { type: Boolean, default: true },
  size: { type: Number, default: 14 },
  showScore: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'change'])

const stars = computed(() => {
  if (props.score != null) return Math.max(0, Math.min(props.max, Number(props.score) / 2))
  return Math.max(0, Math.min(props.max, Number(props.modelValue) || 0))
})

const percent = computed(() => (stars.value / props.max) * 100)

const displayScore = computed(() => {
  if (props.score != null) return Number(props.score).toFixed(1)
  return String(stars.value)
})

function pick(i) {
  emit('update:modelValue', i)
  emit('change', i)
}
</script>

<style scoped>
.rating-stars { display: inline-flex; align-items: center; gap: 6px; }
.rs-track { position: relative; display: inline-block; line-height: 1; letter-spacing: 2px; white-space: nowrap; }
.rs-base { color: var(--ui-surface-3); }
.rs-fill {
  position: absolute;
  left: 0;
  top: 0;
  overflow: hidden;
  color: var(--ui-accent);
  white-space: nowrap;
}
.rs-hit { position: absolute; top: 0; height: 100%; cursor: pointer; }
.is-interactive .rs-hit:hover ~ .rs-hit { opacity: 1; }
.rs-score { font-size: var(--font-sm); font-weight: 700; color: var(--ui-accent); }
</style>
