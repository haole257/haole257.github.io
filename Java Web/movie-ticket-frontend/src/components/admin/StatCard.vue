<template>
  <div class="admin-stat" :style="{ '--stat-color': color }">
    <div class="admin-stat-label">
      <span>{{ label }}</span>
      <el-icon v-if="icon" class="admin-stat-icon"><component :is="icon" /></el-icon>
    </div>
    <el-skeleton v-if="loading" animated :rows="1" style="margin-top: 10px" />
    <div v-else class="admin-stat-value">{{ display }}</div>
    <div v-if="foot" class="admin-stat-foot">
      <span :class="trendClass">{{ trendText }}</span>
      <span v-if="foot"> {{ foot }}</span>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [Number, String], default: 0 },
  color: { type: String, default: '#4F46E5' },
  icon: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  /** 环比百分比，正数为增长 */
  trend: { type: Number, default: null },
  foot: { type: String, default: '' }
})

const display = computed(() => {
  if (typeof props.value === 'string') return props.value
  const n = Number(props.value ?? 0)
  return Number.isFinite(n) ? n.toLocaleString('zh-CN') : '0'
})

const trendText = computed(() => {
  if (props.trend === null || props.trend === undefined) return ''
  const sign = props.trend > 0 ? '↑' : props.trend < 0 ? '↓' : '—'
  return `${sign} ${Math.abs(props.trend).toFixed(1)}%`
})

const trendClass = computed(() => (props.trend > 0 ? 'admin-stat-trend-up' : props.trend < 0 ? 'admin-stat-trend-down' : ''))
</script>
