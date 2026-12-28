<template>
  <div class="admin-card">
    <div class="admin-card-title">
      <span>{{ title }}</span>
      <span v-if="hint" class="admin-card-hint">{{ hint }}</span>
    </div>
    <el-skeleton v-if="loading" animated :rows="5" />
    <div v-else-if="empty" class="chart-empty">
      <el-empty description="当前时间范围内暂无数据" :image-size="70" />
    </div>
    <div v-else ref="chartRef" class="admin-chart" :style="{ height: `${height}px` }" />
  </div>
</template>

<script setup>
import { ref, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart, BarChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent, TitleComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

// 按需注册，避免整包 echarts 打进首屏 chunk
echarts.use([LineChart, BarChart, PieChart, GridComponent, TooltipComponent, LegendComponent, TitleComponent, CanvasRenderer])

const props = defineProps({
  title: { type: String, required: true },
  option: { type: Object, default: () => ({}) },
  height: { type: Number, default: 300 },
  empty: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
  hint: { type: String, default: '' }
})

const chartRef = ref()
let chart = null
let observer = null

function render() {
  if (!chartRef.value || props.empty || props.loading) return
  if (!chart) chart = echarts.init(chartRef.value)
  chart.setOption(props.option || {}, true)
  chart.resize()
}

function dispose() {
  observer?.disconnect()
  observer = null
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
}

function handleResize() { chart?.resize() }

watch(() => [props.option, props.empty, props.loading], async () => {
  await nextTick()
  if (props.empty || props.loading) { dispose(); return }
  if (!chartRef.value) return
  render()
  if (!observer && typeof ResizeObserver !== 'undefined') {
    observer = new ResizeObserver(handleResize)
    observer.observe(chartRef.value)
  }
}, { deep: true })

onMounted(async () => {
  await nextTick()
  render()
  if (chartRef.value && typeof ResizeObserver !== 'undefined') {
    observer = new ResizeObserver(handleResize)
    observer.observe(chartRef.value)
  }
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(dispose)
</script>

<style scoped>
.chart-empty { height: 300px; display: flex; align-items: center; justify-content: center; }
</style>
