<template>
  <div>
    <AdminPageHeader
      title="座位管理"
      description="按影厅维护座位矩阵、座位类型与维修状态；维修变更会受保护地同步至未开场且未被占用的场次座位"
    />

    <div class="admin-stat-grid seat-stat-grid">
      <StatCard label="影厅总数" :value="globalStats.hallTotal" color="#4F46E5" icon="OfficeBuilding" :loading="loading" foot="启用影厅" />
      <StatCard label="座位总数" :value="currentStats.total" color="#F59E0B" icon="Grid" :loading="loading" :foot="selectedHallName ? `当前影厅 · ${selectedHallName}` : '未选择影厅'" />
      <StatCard label="可选座位" :value="currentStats.available" color="#22C55E" icon="CircleCheck" :loading="loading" foot="模板状态 0" />
      <StatCard label="维修座位" :value="currentStats.repair" color="#F87171" icon="Tools" :loading="loading" foot="模板状态 4 · 不可售" />
    </div>

    <div class="admin-card seat-panel">
      <div class="admin-toolbar">
        <el-select v-model="filterCinemaId" placeholder="选择影院" clearable style="width: 190px" @change="handleCinemaChange">
          <el-option v-for="c in cinemas" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="selectedHallId" placeholder="选择影厅" style="width: 220px" @change="handleHallChange">
          <el-option v-for="h in filteredHalls" :key="h.id" :label="`${h.cinemaName || ''} · ${h.name}（${h.seatCount || 0} 座）`" :value="h.id" />
        </el-select>
        <el-tag v-if="currentHall && currentHall.matrixComplete" type="success" effect="dark" size="small">矩阵完整</el-tag>
        <el-tag v-else-if="currentHall" type="warning" effect="dark" size="small">矩阵不完整</el-tag>
        <el-tag v-if="matrix?.structureLocked" type="info" effect="plain" size="small">结构已锁定</el-tag>
        <div class="admin-toolbar-spacer" />
        <el-button :loading="loading" @click="refreshAll">
          <el-icon><Refresh /></el-icon>刷新
        </el-button>
      </div>

      <div v-if="currentHall?.resetLockReason" class="seat-hint">
        <el-icon><Lock /></el-icon>
        <span>{{ currentHall.resetLockReason }}；矩阵补生成与重置不可用，但类型与维修状态仍可维护。</span>
      </div>

      <div class="seat-workspace" v-loading="loading">
        <div v-if="matrix && matrix.rows.length" class="seat-canvas-wrap">
          <div class="screen-bar">银 幕</div>
          <div class="seat-canvas">
            <div v-for="row in matrix.rows" :key="row.rowNo" class="seat-canvas-row">
              <span class="seat-row-label">{{ row.rowLabel }}</span>
              <div class="seat-row-cells">
                <button
                  v-for="s in row.seats"
                  :key="s.id"
                  type="button"
                  class="matrix-seat seat-cell"
                  :class="[seatClass(s), { 'is-selected': selection.has(s.id) }]"
                  :title="`${s.seatCode} · ${seatTypeLabel(s.seatType)}${s.status === 4 ? ' · 维修不可售' : ''}`"
                  @click="toggleSeat(s.id)"
                >{{ s.seatCode }}</button>
              </div>
              <el-button link size="small" class="row-pick" @click="selectRow(row)">选整排</el-button>
            </div>
          </div>
          <div class="matrix-legend">
            <span><i class="legend-dot seat-normal" />普通座</span>
            <span><i class="legend-dot seat-couple" />情侣座</span>
            <span><i class="legend-dot seat-vip" />VIP 座</span>
            <span><i class="legend-dot seat-repair" />维修 / 不可售</span>
            <span><i class="legend-dot seat-selected" />当前选中</span>
            <span class="cell-sub">点击座位可多选，快捷选择整排或按类型筛选</span>
          </div>
        </div>
        <el-empty v-else :description="selectedHallId ? '该影厅暂无座位矩阵，可使用「补生成矩阵」' : '请先选择影厅'" :image-size="90" />
      </div>

      <div class="seat-actions">
        <div class="action-group">
          <span class="action-title">快捷选择</span>
          <el-select v-model="quickRowNo" placeholder="按排选择" clearable style="width: 125px" @change="selectByRow">
            <el-option v-for="r in matrix?.rows || []" :key="r.rowNo" :label="`${r.rowLabel} 排`" :value="r.rowNo" />
          </el-select>
          <el-select v-model="quickType" placeholder="按类型选择" clearable style="width: 130px" @change="selectByType">
            <el-option label="普通座" :value="0" />
            <el-option label="情侣座" :value="1" />
            <el-option label="VIP 座" :value="2" />
          </el-select>
          <el-button :disabled="!selection.size" @click="selection.clear()">清空选择（{{ selection.size }}）</el-button>
        </div>
        <div class="action-group">
          <span class="action-title">模板状态</span>
          <el-button type="danger" plain :disabled="!selection.size || submitting" @click="applyStatus(4)">设为维修</el-button>
          <el-button type="success" plain :disabled="!selection.size || submitting" @click="applyStatus(0)">恢复可选</el-button>
        </div>
        <div class="action-group">
          <span class="action-title">座位类型</span>
          <el-button plain :disabled="!selection.size || submitting" @click="applyType(0)">普通座</el-button>
          <el-button plain :disabled="!selection.size || submitting" @click="applyType(1)">情侣座</el-button>
          <el-button plain :disabled="!selection.size || submitting" @click="applyType(2)">VIP 座</el-button>
        </div>
        <div class="action-group">
          <span class="action-title">矩阵维护</span>
          <el-button plain :disabled="!selectedHallId || submitting" @click="handleGenerate">补生成矩阵</el-button>
          <el-button type="warning" plain :disabled="!selectedHallId || submitting" @click="handleReset">重置矩阵</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import StatCard from '@/components/admin/StatCard.vue'
import {
  getAdminSeatOptions, getAdminSeatHalls, getAdminSeatMatrix, getAdminSeatSyncPreview,
  generateAdminSeatMatrix, resetAdminSeatMatrix,
  patchAdminSeatsStatusBatch, patchAdminSeatsTypeBatch
} from '@/api/admin'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const cinemas = ref([])
const halls = ref([])
const filterCinemaId = ref(null)
const selectedHallId = ref(null)
const matrix = ref(null)
const selection = ref(new Set())
const quickRowNo = ref(null)
const quickType = ref(null)
const globalStats = reactive({ hallTotal: 0 })

const filteredHalls = computed(() =>
  filterCinemaId.value ? halls.value.filter(h => h.cinemaId === filterCinemaId.value) : halls.value
)
const currentHall = computed(() => halls.value.find(h => h.id === selectedHallId.value) || null)
const selectedHallName = computed(() => currentHall.value?.name || '')
const currentStats = computed(() => matrix.value?.stats || {
  total: 0, available: 0, repair: 0, normal: 0, couple: 0, vip: 0, affectedScheduleCount: 0
})

function seatClass(s) {
  if (s.status === 4) return 'seat-repair'
  if (s.seatType === 2) return 'seat-vip'
  if (s.seatType === 1) return 'seat-couple'
  return 'seat-normal'
}

function seatTypeLabel(type) {
  return ['普通座', '情侣座', 'VIP 座'][type] || '普通座'
}

function toggleSeat(id) {
  const next = new Set(selection.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  selection.value = next
}

function selectRow(row) {
  const next = new Set(selection.value)
  row.seats.forEach(s => next.add(s.id))
  selection.value = next
}

function selectByRow(rowNo) {
  const row = matrix.value?.rows.find(r => r.rowNo === rowNo)
  if (row) selectRow(row)
}

function selectByType(type) {
  const next = new Set(selection.value)
  matrix.value?.rows.forEach(r => r.seats.forEach(s => {
    if (s.seatType === type) next.add(s.id)
  }))
  selection.value = next
}

async function loadOptions() {
  const res = await getAdminSeatOptions()
  cinemas.value = res.cinemas || []
  halls.value = res.halls || []
  globalStats.hallTotal = halls.value.length
  const fromRoute = Number(route.query.hallId)
  if (fromRoute && halls.value.some(h => h.id === fromRoute)) {
    selectedHallId.value = fromRoute
    const target = halls.value.find(h => h.id === fromRoute)
    filterCinemaId.value = target?.cinemaId || null
  } else if (!selectedHallId.value && halls.value.length) {
    selectedHallId.value = halls.value[0].id
    filterCinemaId.value = halls.value[0].cinemaId
  }
}

async function loadSeatHalls() {
  const res = await getAdminSeatHalls({ pageNum: 1, pageSize: 100, status: 1 })
  const rows = res.records || res.list || []
  halls.value = rows
  globalStats.hallTotal = res.total ?? rows.length
}

async function loadMatrix() {
  if (!selectedHallId.value) {
    matrix.value = null
    return
  }
  const res = await getAdminSeatMatrix(selectedHallId.value)
  matrix.value = res
  selection.value = new Set()
  quickRowNo.value = null
  quickType.value = null
}

async function refreshAll() {
  loading.value = true
  try {
    await Promise.all([loadOptions(), loadSeatHalls()])
    await loadMatrix()
  } catch (e) {
    console.error(e)
  } finally {
    loading.value = false
  }
}

function handleCinemaChange() {
  const first = filteredHalls.value[0]
  selectedHallId.value = first?.id || null
  loadMatrix()
  if (selectedHallId.value) router.replace({ query: { hallId: selectedHallId.value } })
}

function handleHallChange() {
  loadMatrix()
  if (selectedHallId.value) router.replace({ query: { hallId: selectedHallId.value } })
}

async function applyStatus(status) {
  const seatIds = [...selection.value]
  if (!seatIds.length) return
  const action = status === 4 ? '设为维修不可售' : '恢复为可选'
  submitting.value = true
  try {
    const preview = await getAdminSeatSyncPreview(selectedHallId.value, seatIds)
    const detail = preview.affectedScheduleCount > 0
      ? `\n将受保护同步至 ${preview.affectedScheduleCount} 个未开场场次的 ${preview.affectedSeatCount} 个空闲座位（已锁/已售座位不受影响）。`
      : '\n当前没有可同步的未开场空闲场次座位，仅更新座位模板。'
    await ElMessageBox.confirm(
      `确定将选中的 ${seatIds.length} 个座位${action}？${detail}`,
      '确认批量调整座位状态',
      { type: status === 4 ? 'warning' : 'info', confirmButtonText: '确定', cancelButtonText: '取消' }
    )
    const res = await patchAdminSeatsStatusBatch({ hallId: selectedHallId.value, seatIds, status, syncSchedule: true })
    ElMessage.success(`${action}成功：模板更新 ${res.updatedCount} 座，同步场次座位 ${res.syncedCount} 座`)
    await refreshAll()
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel') console.error(e)
  } finally {
    submitting.value = false
  }
}

async function applyType(seatType) {
  const seatIds = [...selection.value]
  if (!seatIds.length) return
  submitting.value = true
  try {
    await ElMessageBox.confirm(
      `确定将选中的 ${seatIds.length} 个座位类型设为「${seatTypeLabel(seatType)}」？仅修改模板，不影响已有订单。`,
      '确认批量调整座位类型',
      { type: 'info', confirmButtonText: '确定', cancelButtonText: '取消' }
    )
    const res = await patchAdminSeatsTypeBatch({ hallId: selectedHallId.value, seatIds, seatType })
    ElMessage.success(`座位类型更新成功：${res.updatedCount} 座`)
    await refreshAll()
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel') console.error(e)
  } finally {
    submitting.value = false
  }
}

async function handleGenerate() {
  if (!selectedHallId.value) return
  submitting.value = true
  try {
    await ElMessageBox.confirm('确定按影厅当前排数与列数补生成座位矩阵？仅允许矩阵为空的影厅执行。',
      '补生成矩阵', { type: 'info', confirmButtonText: '确定', cancelButtonText: '取消' })
    const res = await generateAdminSeatMatrix(selectedHallId.value)
    ElMessage.success(`补生成成功，共 ${res.stats?.total || 0} 个座位`)
    await refreshAll()
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel') console.error(e)
  } finally {
    submitting.value = false
  }
}

async function handleReset() {
  if (!selectedHallId.value) return
  submitting.value = true
  try {
    await ElMessageBox.confirm(
      '重置将删除现有座位模板并按影厅当前排数/列数重新生成，状态与类型会恢复默认。仅允许无任何排片、场次座位与订单明细引用的影厅执行，确定继续？',
      '重置座位矩阵', { type: 'warning', confirmButtonText: '确定重置', cancelButtonText: '取消' }
    )
    const res = await resetAdminSeatMatrix(selectedHallId.value)
    ElMessage.success(`重置成功，共 ${res.stats?.total || 0} 个座位`)
    await refreshAll()
  } catch (e) {
    if (e !== 'cancel' && e?.message !== 'cancel') console.error(e)
  } finally {
    submitting.value = false
  }
}

onMounted(refreshAll)
</script>

<style scoped>
.seat-stat-grid { margin-bottom: 16px; }
.seat-panel { padding-bottom: 18px; }
.seat-hint {
  display: flex; align-items: center; gap: 8px;
  margin: 0 0 14px; padding: 10px 14px; border-radius: 10px;
  background: var(--ui-warning-bg, #3A2A12); border: 1px solid var(--ui-warning-border, #6B4A1D);
  color: var(--ui-warning-text, #FBBF24); font-size: 13px;
}
.seat-workspace { min-height: 260px; padding: 12px 4px; }
.seat-canvas-wrap { display: flex; flex-direction: column; align-items: center; }
.screen-bar {
  width: min(720px, 90%); text-align: center; letter-spacing: 8px;
  padding: 8px 0; margin-bottom: 20px; border-radius: 0 0 48px 48px;
  background: linear-gradient(180deg, var(--color-primary, #6366F1), transparent);
  color: var(--text-primary, #F8FAFC); font-size: 13px; font-weight: 700;
}
.seat-canvas { max-height: 56vh; overflow: auto; width: 100%; display: flex; flex-direction: column; align-items: center; gap: 7px; }
.seat-canvas-row { display: flex; align-items: center; gap: 8px; }
.seat-row-label { width: 24px; flex: 0 0 24px; text-align: center; font-weight: 700; color: var(--admin-text); }
.seat-row-cells { display: flex; flex-wrap: wrap; gap: 6px; justify-content: center; }
.seat-cell { min-width: 44px; padding: 5px 4px; border-radius: 6px; font-size: 11px; font-weight: 700; border: 2px solid transparent; cursor: pointer; transition: transform .12s ease, box-shadow .12s ease; }
.seat-cell:hover { transform: translateY(-1px); }
.seat-cell.is-selected { border-color: #818CF8; box-shadow: 0 0 0 2px rgba(129, 140, 248, .35); }
.seat-normal { background: var(--seat-available, #38BDF8); color: #082F49; }
.seat-couple { background: #EC4899; color: #3B071E; }
.seat-vip { background: var(--color-price, #F59E0B); color: #451A03; }
.seat-repair { background: #334155; color: #F8FAFC; }
.row-pick { margin-left: 6px; font-size: 11px; }
.matrix-legend { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; justify-content: center; font-size: 12px; color: var(--admin-text); margin-top: 16px; }
.legend-dot { display: inline-block; width: 12px; height: 12px; border-radius: 3px; margin-right: 5px; vertical-align: -1px; }
.legend-dot.seat-selected { background: #6366F1; border: 2px solid #818CF8; box-sizing: border-box; }
.cell-sub { color: var(--text-muted-light); }
.seat-actions { display: flex; flex-wrap: wrap; gap: 12px 26px; padding-top: 16px; border-top: 1px solid var(--admin-border, #26324A); }
.action-group { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.action-title { font-size: 12px; font-weight: 700; color: var(--text-muted-light); margin-right: 2px; }
</style>
