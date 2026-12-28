<template>
  <div>
    <AdminPageHeader
      title="影院影厅"
      description="维护影院资料与影厅规模；新增影厅会自动生成座位矩阵，已生成座位或存在排片的影厅锁定结构字段"
    />

    <div class="admin-stat-grid cinema-stat-grid">
      <StatCard label="影院总数" :value="summary.cinemaTotal" color="#4F46E5" icon="OfficeBuilding" :loading="summaryLoading" foot="全部影院" />
      <StatCard label="营业中影院" :value="summary.cinemaOpen" color="#22C55E" icon="Shop" :loading="summaryLoading" foot="status = 营业" />
      <StatCard label="影厅总数" :value="summary.hallTotal" color="#7C3AED" icon="HomeFilled" :loading="summaryLoading" foot="全部影厅" />
      <StatCard label="座位总数" :value="summary.seatTotal" color="#F59E0B" icon="Grid" :loading="summaryLoading" foot="已生成座位矩阵" />
    </div>

    <el-tabs v-model="activeTab" class="cinema-tabs">
      <!-- ---------------- 影院管理 ---------------- -->
      <el-tab-pane label="影院管理" name="cinemas">
        <AdminTable
          v-model:pageNum="cinemaPageNum"
          v-model:pageSize="cinemaPageSize"
          :data="cinemaList"
          :columns="cinemaColumns"
          :loading="cinemaLoading"
          :total="cinemaTotal"
          storage-key="admin_cinemas"
          export-name="影院资料"
          :operation-width="200"
          @change="loadCinemas"
          @refresh="refreshAll"
        >
          <template #toolbar>
            <el-input v-model="cinemaQuery.name" placeholder="搜索影院名称" clearable style="width: 190px" @keyup.enter="handleCinemaSearch" />
            <el-select v-model="cinemaQuery.status" placeholder="营业状态" clearable style="width: 130px">
              <el-option label="营业中" :value="1" />
              <el-option label="停业" :value="0" />
            </el-select>
            <el-button type="primary" @click="handleCinemaSearch">查询</el-button>
            <el-button @click="handleCinemaReset">重置</el-button>
          </template>

          <template #actions>
            <el-button type="primary" @click="openCinemaCreate">
              <el-icon><Plus /></el-icon>新增影院
            </el-button>
          </template>

          <template #col-status="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '营业中' : '停业' }}</el-tag>
          </template>

          <template #col-hallCount="{ row }">
            <span class="ui-tabular">{{ row.hallCount || 0 }}</span>
          </template>

          <template #operation="{ row }">
            <el-button link type="primary" @click="openCinemaEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="changeCinemaStatus(row, row.status === 1 ? 0 : 1)">
              {{ row.status === 1 ? '停业' : '营业' }}
            </el-button>
            <el-button v-if="row.deletable" link type="danger" @click="handleDeleteCinema(row)">删除</el-button>
          </template>
        </AdminTable>
      </el-tab-pane>

      <!-- ---------------- 影厅管理 ---------------- -->
      <el-tab-pane label="影厅管理" name="halls">
        <AdminTable
          v-model:pageNum="hallPageNum"
          v-model:pageSize="hallPageSize"
          :data="hallList"
          :columns="hallColumns"
          :loading="hallLoading"
          :total="hallTotal"
          storage-key="admin_halls"
          export-name="影厅资料"
          :operation-width="260"
          @change="loadHalls"
          @refresh="refreshAll"
        >
          <template #toolbar>
            <el-select v-model="hallQuery.cinemaId" placeholder="所属影院" clearable filterable style="width: 200px">
              <el-option v-for="c in cinemaOptions" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
            <el-input v-model="hallQuery.name" placeholder="搜索影厅名称" clearable style="width: 160px" @keyup.enter="handleHallSearch" />
            <el-select v-model="hallQuery.seatType" placeholder="影厅类型" clearable style="width: 130px">
              <el-option v-for="t in hallTypes" :key="t" :label="t" :value="t" />
            </el-select>
            <el-select v-model="hallQuery.status" placeholder="启用状态" clearable style="width: 120px">
              <el-option label="启用" :value="1" />
              <el-option label="停用" :value="0" />
            </el-select>
            <el-button type="primary" @click="handleHallSearch">查询</el-button>
            <el-button @click="handleHallReset">重置</el-button>
          </template>

          <template #actions>
            <el-button type="primary" @click="openHallCreate">
              <el-icon><Plus /></el-icon>新增影厅
            </el-button>
          </template>

          <template #col-status="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>

          <template #col-seatCount="{ row }">
            <span class="ui-tabular">{{ row.seatCount || 0 }}</span>
          </template>

          <template #col-structureLocked="{ row }">
            <el-tag v-if="row.structureLocked" size="small" type="warning" effect="plain">已锁定</el-tag>
            <span v-else class="cell-sub">可调整</span>
          </template>

          <template #operation="{ row }">
            <el-button link type="primary" @click="openHallEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="changeHallStatus(row, row.status === 1 ? 0 : 1)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button link @click="openMatrix(row)">座位矩阵</el-button>
            <el-button v-if="row.deletable" link type="danger" @click="handleDeleteHall(row)">删除</el-button>
          </template>
        </AdminTable>
      </el-tab-pane>
    </el-tabs>

    <!-- 新增 / 编辑影院 -->
    <el-dialog
      v-model="cinemaDialog"
      :title="cinemaEditingId ? `编辑影院 #${cinemaEditingId}` : '新增影院'"
      width="min(680px, 92vw)"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-form ref="cinemaFormRef" :model="cinemaForm" :rules="cinemaRules" label-width="96px">
        <el-form-item label="影院名称" prop="name">
          <el-input v-model="cinemaForm.name" placeholder="如：烧冻鸡翅国际影城（天河城店）" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="影院地址" prop="address">
          <el-input v-model="cinemaForm.address" placeholder="详细地址" maxlength="255" show-word-limit />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="cinemaForm.phone" placeholder="如：020-38880001" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="营业状态" prop="status">
              <el-select v-model="cinemaForm.status" style="width: 100%">
                <el-option label="营业中" :value="1" />
                <el-option label="停业" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="经度" prop="longitude">
              <el-input-number v-model="cinemaForm.longitude" :min="-180" :max="180" :precision="6" :step="0.000001" :controls="false" placeholder="可选" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="纬度" prop="latitude">
              <el-input-number v-model="cinemaForm.latitude" :min="-90" :max="90" :precision="6" :step="0.000001" :controls="false" placeholder="可选" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="field-tip">经纬度为可选项，用于后续地图展示；停业影院不会出现在用户端与排片选项中。</div>
      </el-form>
      <template #footer>
        <el-button @click="cinemaDialog = false">取消</el-button>
        <el-button type="primary" :loading="cinemaSubmitting" @click="submitCinema">{{ cinemaEditingId ? '保存修改' : '确认新增' }}</el-button>
      </template>
    </el-dialog>

    <!-- 新增 / 编辑影厅 -->
    <el-dialog
      v-model="hallDialog"
      :title="hallEditingId ? `编辑影厅 #${hallEditingId}` : '新增影厅'"
      width="min(680px, 92vw)"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-alert
        v-if="hallEditingId && hallLocked"
        type="warning"
        :closable="false"
        show-icon
        title="该影厅已生成座位或存在排片，所属影院、排数与每排座位数不可修改；如需调整请新建影厅"
        class="hall-lock-alert"
      />
      <el-form ref="hallFormRef" :model="hallForm" :rules="hallRules" label-width="110px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="所属影院" prop="cinemaId">
              <el-select v-model="hallForm.cinemaId" placeholder="请选择影院" filterable :disabled="hallEditingId && hallLocked" style="width: 100%">
                <el-option v-for="c in cinemaOptions" :key="c.id" :label="c.name" :value="c.id" :disabled="c.status !== 1 && c.id !== hallForm.cinemaId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="影厅名称" prop="name">
              <el-input v-model="hallForm.name" placeholder="如：1号IMAX厅" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="影厅类型" prop="seatType">
              <el-select v-model="hallForm.seatType" placeholder="请选择类型" filterable allow-create default-first-option style="width: 100%">
                <el-option v-for="t in hallTypes" :key="t" :label="t" :value="t" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用状态" prop="status">
              <el-select v-model="hallForm.status" style="width: 100%">
                <el-option label="启用" :value="1" />
                <el-option label="停用" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="座位排数" prop="rowCount">
              <el-input-number v-model="hallForm.rowCount" :min="1" :max="26" :disabled="hallEditingId && hallLocked" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="每排座位数" prop="columnCount">
              <el-input-number v-model="hallForm.columnCount" :min="1" :max="30" :disabled="hallEditingId && hallLocked" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="field-tip">
          排数上限 26（A~Z 编码）、每排上限 30，单个影厅不超过 500 个座位；新增时将自动生成
          <b>{{ (hallForm.rowCount || 0) * (hallForm.columnCount || 0) }}</b> 个座位，VIP 厅前两排标记为 VIP 座。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="hallDialog = false">取消</el-button>
        <el-button type="primary" :loading="hallSubmitting" @click="submitHall">{{ hallEditingId ? '保存修改' : '确认新增' }}</el-button>
      </template>
    </el-dialog>

    <!-- 座位矩阵只读预览 -->
    <el-dialog v-model="matrixVisible" :title="`座位矩阵 · ${matrixHall?.name || ''}`" width="min(820px, 92vw)" :close-on-click-modal="false">
      <div v-if="matrixHall" class="matrix-meta">
        <span>所属影院：{{ matrixHall.cinemaName || '-' }}</span>
        <span>规模：{{ matrixHall.rowCount }} 排 × {{ matrixHall.columnCount }} 列</span>
        <span>实际座位：{{ matrixSeats.length }}</span>
      </div>
      <div v-loading="matrixLoading" class="matrix-wrap">
        <div v-for="row in matrixRows" :key="row.label" class="matrix-row">
          <span class="matrix-row-label">{{ row.label }}</span>
          <span
            v-for="s in row.seats"
            :key="s.id"
            class="matrix-seat"
            :class="seatClass(s)"
            :title="`${s.seatCode} · ${seatTypeLabel(s.seatType)}${s.status === 4 ? ' · 维修' : ''}`"
          >{{ s.seatCode }}</span>
        </div>
        <el-empty v-if="!matrixLoading && !matrixSeats.length" description="该影厅暂无座位矩阵" :image-size="72" />
      </div>
      <div class="matrix-legend">
        <span><i class="legend-dot seat-normal" />普通座</span>
        <span><i class="legend-dot seat-couple" />情侣座</span>
        <span><i class="legend-dot seat-vip" />VIP 座</span>
        <span><i class="legend-dot seat-repair" />维修/不可售</span>
        <span class="cell-sub">只读预览，类型与维修状态可在座位管理中维护</span>
        <el-button v-if="matrixHall" link type="primary" class="matrix-link" @click="goSeats(matrixHall.id)">
          前往座位管理<el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import StatCard from '@/components/admin/StatCard.vue'
import {
  getAdminCinemas, getAdminCinemaOptions, getAdminCinemaDetail,
  createAdminCinema, updateAdminCinema, patchAdminCinemaStatus, deleteAdminCinema,
  getAdminHalls, getAdminHallDetail, createAdminHall, updateAdminHall,
  patchAdminHallStatus, deleteAdminHall
} from '@/api/admin'

const router = useRouter()
const activeTab = ref('cinemas')

function goSeats(hallId) {
  matrixVisible.value = false
  router.push({ path: '/admin/seats', query: { hallId } })
}

const cinemaColumns = [
  { prop: 'name', label: '影院名称', minWidth: 210, required: true },
  { prop: 'address', label: '地址', minWidth: 230 },
  { prop: 'phone', label: '联系电话', width: 145 },
  { prop: 'status', label: '营业状态', width: 100 },
  { prop: 'hallCount', label: '影厅数', width: 95, align: 'right' },
  { prop: 'scheduleCount', label: '排片场次', width: 100, align: 'right', formatter: v => v || 0 },
  { prop: 'createTime', label: '创建时间', width: 165, formatter: v => (v ? String(v).replace('T', ' ').slice(0, 16) : '-') }
]

const hallColumns = [
  { prop: 'cinemaName', label: '所属影院', minWidth: 190 },
  { prop: 'name', label: '影厅名称', minWidth: 150, required: true },
  { prop: 'seatType', label: '影厅类型', width: 130 },
  { prop: 'seatScale', label: '座位规模', width: 150, formatter: (v, row) => `${row.rowCount} × ${row.columnCount} = ${row.rowCount * row.columnCount}` },
  { prop: 'seatCount', label: '实际座位', width: 100, align: 'right' },
  { prop: 'status', label: '启用状态', width: 100 },
  { prop: 'scheduleCount', label: '排片场次', width: 100, align: 'right', formatter: v => v || 0 },
  { prop: 'structureLocked', label: '结构锁定', width: 110 }
]

const cinemaList = ref([])
const cinemaTotal = ref(0)
const cinemaLoading = ref(false)
const cinemaPageNum = ref(1)
const cinemaPageSize = ref(20)
const cinemaQuery = reactive({ name: '', status: null })

const hallList = ref([])
const hallTotal = ref(0)
const hallLoading = ref(false)
const hallPageNum = ref(1)
const hallPageSize = ref(20)
const hallQuery = reactive({ cinemaId: null, name: '', seatType: null, status: null })

const cinemaOptions = ref([])
const hallTypes = ref([])
const summaryLoading = ref(false)
const summary = reactive({ cinemaTotal: 0, cinemaOpen: 0, hallTotal: 0, seatTotal: 0 })

const cinemaDialog = ref(false)
const cinemaSubmitting = ref(false)
const cinemaEditingId = ref(null)
const cinemaFormRef = ref(null)
const cinemaForm = reactive({ name: '', address: '', phone: '', longitude: null, latitude: null, status: 1 })
const cinemaRules = {
  name: [{ required: true, message: '请填写影院名称', trigger: 'blur' }],
  address: [{ required: true, message: '请填写影院地址', trigger: 'blur' }],
  status: [{ required: true, message: '请选择营业状态', trigger: 'change' }]
}

const hallDialog = ref(false)
const hallSubmitting = ref(false)
const hallEditingId = ref(null)
const hallLocked = ref(false)
const hallFormRef = ref(null)
const hallForm = reactive({ cinemaId: null, name: '', seatType: '普通厅', rowCount: 8, columnCount: 10, status: 1 })
const hallRules = {
  cinemaId: [{ required: true, message: '请选择所属影院', trigger: 'change' }],
  name: [{ required: true, message: '请填写影厅名称', trigger: 'blur' }],
  seatType: [{ required: true, message: '请选择影厅类型', trigger: 'change' }],
  rowCount: [{ required: true, message: '请填写座位排数', trigger: 'blur' }],
  columnCount: [{ required: true, message: '请填写每排座位数', trigger: 'blur' }],
  status: [{ required: true, message: '请选择启用状态', trigger: 'change' }]
}

const matrixVisible = ref(false)
const matrixLoading = ref(false)
const matrixHall = ref(null)
const matrixSeats = ref([])
const matrixRows = computed(() => {
  const grouped = new Map()
  matrixSeats.value.forEach(s => {
    const key = s.rowNo
    if (!grouped.has(key)) grouped.set(key, [])
    grouped.get(key).push(s)
  })
  return Array.from(grouped.entries())
    .sort((a, b) => a[0] - b[0])
    .map(([rowNo, seats]) => ({ label: String.fromCharCode(64 + rowNo), seats }))
})

function seatClass(s) {
  if (s.status === 4) return 'seat-repair'
  if (s.seatType === 2) return 'seat-vip'
  if (s.seatType === 1) return 'seat-couple'
  return 'seat-normal'
}

function seatTypeLabel(t) {
  return ({ 0: '普通座', 1: '情侣座', 2: 'VIP座' })[t] || '普通座'
}

async function loadOptions() {
  try {
    const data = await getAdminCinemaOptions()
    cinemaOptions.value = data.cinemas || []
    hallTypes.value = data.hallTypes || []
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function loadCinemas() {
  cinemaLoading.value = true
  try {
    const data = await getAdminCinemas({
      pageNum: cinemaPageNum.value,
      pageSize: cinemaPageSize.value,
      name: cinemaQuery.name || undefined,
      status: cinemaQuery.status ?? undefined
    })
    cinemaList.value = data.records || []
    cinemaTotal.value = Number(data.total || 0)
  } catch (e) {
    cinemaList.value = []
    cinemaTotal.value = 0
  } finally {
    cinemaLoading.value = false
  }
}

async function loadHalls() {
  hallLoading.value = true
  try {
    const data = await getAdminHalls({
      pageNum: hallPageNum.value,
      pageSize: hallPageSize.value,
      cinemaId: hallQuery.cinemaId || undefined,
      name: hallQuery.name || undefined,
      seatType: hallQuery.seatType || undefined,
      status: hallQuery.status ?? undefined
    })
    hallList.value = data.records || []
    hallTotal.value = Number(data.total || 0)
  } catch (e) {
    hallList.value = []
    hallTotal.value = 0
  } finally {
    hallLoading.value = false
  }
}

async function loadSummary() {
  summaryLoading.value = true
  try {
    const [cinemas, halls] = await Promise.all([
      getAdminCinemas({ pageNum: 1, pageSize: 100 }),
      getAdminHalls({ pageNum: 1, pageSize: 100 })
    ])
    const cRows = cinemas.records || []
    const hRows = halls.records || []
    summary.cinemaTotal = Number(cinemas.total || 0)
    summary.cinemaOpen = cRows.filter(r => r.status === 1).length
    summary.hallTotal = Number(halls.total || 0)
    summary.seatTotal = hRows.reduce((sum, r) => sum + Number(r.seatCount || 0), 0)
  } catch (e) { /* 统一由响应拦截器提示 */ } finally {
    summaryLoading.value = false
  }
}

function refreshAll() {
  loadCinemas()
  loadHalls()
  loadOptions()
  loadSummary()
}

function handleCinemaSearch() { cinemaPageNum.value = 1; loadCinemas() }
function handleCinemaReset() {
  cinemaQuery.name = ''
  cinemaQuery.status = null
  handleCinemaSearch()
}
function handleHallSearch() { hallPageNum.value = 1; loadHalls() }
function handleHallReset() {
  hallQuery.cinemaId = null
  hallQuery.name = ''
  hallQuery.seatType = null
  hallQuery.status = null
  handleHallSearch()
}

function resetCinemaForm() {
  Object.assign(cinemaForm, { name: '', address: '', phone: '', longitude: null, latitude: null, status: 1 })
  cinemaEditingId.value = null
}

function resetHallForm() {
  Object.assign(hallForm, { cinemaId: null, name: '', seatType: '普通厅', rowCount: 8, columnCount: 10, status: 1 })
  hallEditingId.value = null
  hallLocked.value = false
}

async function openCinemaCreate() {
  resetCinemaForm()
  await loadOptions()
  cinemaDialog.value = true
}

async function openCinemaEdit(row) {
  resetCinemaForm()
  cinemaEditingId.value = row.id
  try {
    const detail = await getAdminCinemaDetail(row.id)
    Object.assign(cinemaForm, {
      name: detail.name,
      address: detail.address,
      phone: detail.phone || '',
      longitude: detail.longitude ?? null,
      latitude: detail.latitude ?? null,
      status: detail.status
    })
    cinemaDialog.value = true
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function submitCinema() {
  if (!cinemaFormRef.value) return
  try { await cinemaFormRef.value.validate() } catch (e) { return }
  cinemaSubmitting.value = true
  try {
    if (cinemaEditingId.value) {
      await updateAdminCinema(cinemaEditingId.value, { ...cinemaForm })
      ElMessage.success('影院资料已更新')
    } else {
      await createAdminCinema({ ...cinemaForm })
      ElMessage.success('影院已新增')
    }
    cinemaDialog.value = false
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ } finally {
    cinemaSubmitting.value = false
  }
}

async function changeCinemaStatus(row, status) {
  try {
    await patchAdminCinemaStatus(row.id, status)
    ElMessage.success(status === 1 ? '已恢复营业' : '已停业')
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function handleDeleteCinema(row) {
  try {
    await ElMessageBox.confirm(`确认删除影院「${row.name}」吗？仅无影厅与排片关联时允许删除。`, '危险操作二次确认', {
      type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger'
    })
  } catch (e) { return }
  try {
    await deleteAdminCinema(row.id)
    ElMessage.success('影院已删除')
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function openHallCreate() {
  resetHallForm()
  await loadOptions()
  hallDialog.value = true
}

async function openHallEdit(row) {
  resetHallForm()
  hallEditingId.value = row.id
  try {
    const detail = await getAdminHallDetail(row.id)
    hallLocked.value = Boolean(detail.structureLocked)
    Object.assign(hallForm, {
      cinemaId: detail.cinemaId,
      name: detail.name,
      seatType: detail.seatType || '普通厅',
      rowCount: detail.rowCount,
      columnCount: detail.columnCount,
      status: detail.status
    })
    await loadOptions()
    hallDialog.value = true
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function submitHall() {
  if (!hallFormRef.value) return
  try { await hallFormRef.value.validate() } catch (e) { return }
  hallSubmitting.value = true
  try {
    if (hallEditingId.value) {
      await updateAdminHall(hallEditingId.value, { ...hallForm })
      ElMessage.success('影厅资料已更新')
    } else {
      const created = await createAdminHall({ ...hallForm })
      ElMessage.success(`影厅已新增，生成 ${created.seatCount || 0} 个座位`)
    }
    hallDialog.value = false
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ } finally {
    hallSubmitting.value = false
  }
}

async function changeHallStatus(row, status) {
  try {
    await patchAdminHallStatus(row.id, status)
    ElMessage.success(status === 1 ? '已启用' : '已停用')
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function handleDeleteHall(row) {
  try {
    await ElMessageBox.confirm(
      `确认删除影厅「${row.name}」吗？将同时清理该厅的 ${row.seatCount || 0} 个座位；仅无排片场次与场次座位时允许删除。`,
      '危险操作二次确认',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger' }
    )
  } catch (e) { return }
  try {
    await deleteAdminHall(row.id)
    ElMessage.success('影厅已删除')
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function openMatrix(row) {
  matrixHall.value = row
  matrixSeats.value = []
  matrixVisible.value = true
  matrixLoading.value = true
  try {
    const detail = await getAdminHallDetail(row.id)
    matrixHall.value = detail
    matrixSeats.value = detail.seats || []
  } catch (e) { /* 统一由响应拦截器提示 */ } finally {
    matrixLoading.value = false
  }
}

onMounted(() => {
  loadOptions()
  loadCinemas()
  loadHalls()
  loadSummary()
})
</script>

<style scoped>
.cinema-stat-grid { margin-bottom: 16px; }
.cinema-tabs :deep(.el-tabs__header) { margin-bottom: 16px; }
.cell-sub { color: var(--text-muted-light); font-size: 12px; }
.field-tip { font-size: 12px; color: var(--text-muted-light); line-height: 1.6; margin-top: 4px; }
.field-tip b { color: var(--color-price-hover, #F59E0B); }
.hall-lock-alert { margin-bottom: 16px; }
.matrix-meta { display: flex; gap: 18px; flex-wrap: wrap; font-size: 13px; color: var(--admin-text); margin-bottom: 12px; }
.matrix-wrap { max-height: 58vh; overflow: auto; padding: 4px 2px 10px; }
.matrix-row { display: flex; align-items: center; gap: 6px; margin-bottom: 6px; }
.matrix-row-label { width: 24px; flex: 0 0 24px; font-weight: 700; color: var(--admin-text); }
.matrix-seat { min-width: 46px; padding: 5px 2px; text-align: center; border-radius: 6px; font-size: 11px; font-weight: 700; }
.seat-normal { background: var(--seat-available, #38BDF8); color: #082F49; }
.seat-couple { background: #EC4899; color: #3B071E; }
.seat-vip { background: var(--color-price, #F59E0B); color: #451A03; }
.seat-repair { background: #334155; color: #F8FAFC; }
.matrix-legend { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; font-size: 12px; color: var(--admin-text); margin-top: 10px; }
.matrix-link { margin-left: auto; font-weight: 700; }
.legend-dot { display: inline-block; width: 12px; height: 12px; border-radius: 3px; margin-right: 5px; vertical-align: -1px; }
</style>
