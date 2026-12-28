<template>
  <div>
    <AdminPageHeader
      title="排片管理"
      description="新增与调整场次、票价与售卖状态；存在订单或占用座位时自动锁定核心字段，避免影响已售电子票"
    />

    <div class="admin-stat-grid sched-stat-grid">
      <StatCard label="排片总数" :value="summary.total" color="#4F46E5" icon="Calendar" :loading="summaryLoading" foot="最近 100 场统计" />
      <StatCard label="正常售票" :value="summary.selling" color="#22C55E" icon="Tickets" :loading="summaryLoading" foot="场次与售票状态均正常" />
      <StatCard label="已停售" :value="summary.paused" color="#F59E0B" icon="Lock" :loading="summaryLoading" foot="sale_status = 停售" />
      <StatCard label="关联订单" :value="summary.orders" color="#EF4444" icon="Document" :loading="summaryLoading" foot="未取消订单合计" />
    </div>

    <AdminTable
      v-model:pageNum="pageNum"
      v-model:pageSize="pageSize"
      :data="list"
      :columns="columns"
      :loading="loading"
      :total="total"
      storage-key="admin_schedules"
      export-name="排片场次"
      :operation-width="260"
      @change="loadList"
      @refresh="refreshAll"
    >
      <template #toolbar>
        <el-date-picker
          v-model="query.dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="~"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 236px"
        />
        <el-select v-model="query.movieId" placeholder="电影" clearable filterable style="width: 150px">
          <el-option v-for="m in options.movies" :key="m.id" :label="m.name" :value="m.id" />
        </el-select>
        <el-select v-model="query.cinemaId" placeholder="影院" clearable filterable style="width: 150px" @change="onFilterCinemaChange">
          <el-option v-for="c in options.cinemas" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="query.hallId" placeholder="影厅" clearable style="width: 130px">
          <el-option v-for="h in filterHalls(query.cinemaId)" :key="h.id" :label="h.name" :value="h.id" />
        </el-select>
        <el-select v-model="query.status" placeholder="场次状态" clearable style="width: 120px">
          <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-select v-model="query.saleStatus" placeholder="售票状态" clearable style="width: 110px">
          <el-option v-for="s in SALE_STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </template>

      <template #actions>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新增排片
        </el-button>
      </template>

      <template #col-startTime="{ row }">
        <div class="sched-time ui-tabular">{{ dateTime(row.startTime) }}</div>
        <div v-if="row.duration" class="sched-sub">片长 {{ row.duration }} 分钟</div>
      </template>

      <template #col-endTime="{ row }">
        <span class="ui-tabular">{{ dateTime(row.endTime) }}</span>
      </template>

      <template #col-price="{ row }">
        <b class="ui-tabular">{{ amount(row.price) }}</b>
      </template>

      <template #col-seats="{ row }">
        <span class="ui-tabular">{{ row.availableSeats ?? '-' }} / {{ row.totalSeats ?? '-' }}</span>
        <div v-if="row.soldSeats" class="sched-sub">已售 {{ row.soldSeats }}</div>
      </template>

      <template #col-scheduleType="{ row }">
        {{ TYPE_LABEL[row.scheduleType] || '普通场' }}
      </template>

      <template #col-saleStatus="{ row }">
        <el-tag size="small" :type="SALE_STATUS_TAG[row.saleStatus] || 'info'">
          {{ SALE_STATUS_LABEL[row.saleStatus] || '未知' }}
        </el-tag>
      </template>

      <template #col-status="{ row }">
        <el-tag size="small" :type="STATUS_TAG[row.status] || 'info'">
          {{ STATUS_LABEL[row.status] || '未知' }}
        </el-tag>
      </template>

      <template #col-orderCount="{ row }">
        <span :class="{ 'sched-has-orders': row.orderCount > 0 }" class="ui-tabular">{{ row.orderCount || 0 }}</span>
      </template>

      <template #operation="{ row }">
        <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
        <el-button
          v-if="row.status === 1"
          link
          :type="row.saleStatus === 2 ? 'success' : 'warning'"
          @click="changeSaleStatus(row, row.saleStatus === 2 ? 1 : 2)"
        >{{ row.saleStatus === 2 ? '恢复售票' : '停售' }}</el-button>
        <el-button v-if="row.status === 1 && row.coreEditable" link type="danger" @click="cancelSchedule(row)">取消</el-button>
        <el-button v-if="row.coreEditable" link type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </AdminTable>

    <!-- 新增 / 编辑排片 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? `编辑排片 #${editingId}` : '新增排片'"
      width="min(720px, 92vw)"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-alert
        v-if="coreLocked"
        type="warning"
        :closable="false"
        show-icon
        class="sched-lock-tip"
        :title="impact.coreLockReason || '该场次已有关联订单或占用座位，核心字段已锁定'"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" class="sched-form">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="影院" prop="cinemaId">
              <el-select v-model="form.cinemaId" :disabled="coreLocked" placeholder="请选择影院" style="width: 100%" @change="onFormCinemaChange">
                <el-option v-for="c in options.cinemas" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="影厅" prop="hallId">
              <el-select v-model="form.hallId" :disabled="coreLocked || !form.cinemaId" placeholder="请选择影厅" style="width: 100%">
                <el-option v-for="h in filterHalls(form.cinemaId)" :key="h.id" :label="`${h.name}（${h.rowCount}×${h.columnCount}）`" :value="h.id" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="电影" prop="movieId">
          <el-select v-model="form.movieId" :disabled="coreLocked" placeholder="请选择电影" filterable style="width: 100%" @change="onFormMovieChange">
            <el-option v-for="m in options.movies" :key="m.id" :label="`${m.name}（${m.duration} 分钟）`" :value="m.id" />
          </el-select>
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="开场时间" prop="startTime">
              <el-date-picker
                v-model="form.startTime"
                :disabled="coreLocked"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                format="YYYY-MM-DD HH:mm"
                placeholder="选择开场时间"
                style="width: 100%"
                @change="onStartTimeChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束时间" prop="endTime">
              <el-date-picker
                v-model="form.endTime"
                :disabled="coreLocked"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                format="YYYY-MM-DD HH:mm"
                placeholder="留空按片长 + 15 分钟自动推算"
                style="width: 100%"
                @change="endTimeTouched = true"
              />
              <div class="field-tip">含片尾与散场时间；留空自动推算</div>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="场次票价" prop="price">
              <el-input-number v-model="form.price" :min="0.01" :max="9999" :step="5" :precision="2" style="width: 100%" />
              <div class="field-tip">订单明细已快照票价，改价仅影响新订单</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="场次类型" prop="scheduleType">
              <el-select v-model="form.scheduleType" style="width: 100%">
                <el-option v-for="t in TYPE_OPTIONS" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="语言版本" prop="languageVersion">
              <el-input v-model="form.languageVersion" placeholder="如：普通话原声" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="售票状态" prop="saleStatus">
              <el-select v-model="form.saleStatus" style="width: 100%">
                <el-option v-for="s in SALE_STATUS_OPTIONS.filter(x => x.value !== 3)" :key="s.value" :label="s.label" :value="s.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="可退票">
              <el-switch v-model="form.refundable" :active-value="1" :inactive-value="0" active-text="允许" inactive-text="禁止" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="可改签">
              <el-switch v-model="form.changeable" :active-value="1" :inactive-value="0" active-text="允许" inactive-text="禁止" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">{{ editingId ? '保存修改' : '确认新增' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import StatCard from '@/components/admin/StatCard.vue'
import {
  getAdminSchedules, getScheduleOptions, getScheduleImpact,
  createSchedule, updateSchedule, patchScheduleStatus, deleteSchedule
} from '@/api/admin'
import { amount, dateTime } from '@/utils/format'

const TYPE_OPTIONS = [
  { value: 1, label: '普通场' },
  { value: 2, label: '首映场' },
  { value: 3, label: 'IMAX' },
  { value: 4, label: '特惠场' }
]
const TYPE_LABEL = Object.fromEntries(TYPE_OPTIONS.map(t => [t.value, t.label]))

const STATUS_OPTIONS = [
  { value: 1, label: '售票中' },
  { value: 2, label: '已开场' },
  { value: 3, label: '已结束' },
  { value: 4, label: '已取消' }
]
const STATUS_LABEL = Object.fromEntries(STATUS_OPTIONS.map(s => [s.value, s.label]))
const STATUS_TAG = { 1: 'success', 2: 'warning', 3: 'info', 4: 'danger' }

const SALE_STATUS_OPTIONS = [
  { value: 1, label: '售票中' },
  { value: 2, label: '已停售' },
  { value: 3, label: '已售罄' }
]
const SALE_STATUS_LABEL = Object.fromEntries(SALE_STATUS_OPTIONS.map(s => [s.value, s.label]))
const SALE_STATUS_TAG = { 1: 'success', 2: 'warning', 3: 'info' }

const columns = [
  { prop: 'startTime', label: '开场时间', width: 165, required: true },
  { prop: 'endTime', label: '结束时间', width: 165 },
  { prop: 'movieName', label: '电影', minWidth: 140 },
  { prop: 'cinemaName', label: '影院', minWidth: 130 },
  { prop: 'hallName', label: '影厅', minWidth: 120 },
  { prop: 'price', label: '票价', width: 100, align: 'right' },
  { prop: 'seats', label: '余票/总座', width: 120, align: 'center' },
  { prop: 'scheduleType', label: '场次类型', width: 100 },
  { prop: 'saleStatus', label: '售票状态', width: 100 },
  { prop: 'status', label: '场次状态', width: 100 },
  { prop: 'orderCount', label: '订单数', width: 90, align: 'right' }
]

const list = ref([])
const total = ref(0)
const loading = ref(false)
const summaryLoading = ref(false)
const summary = reactive({ total: 0, selling: 0, paused: 0, orders: 0 })
const pageNum = ref(1)
const pageSize = ref(20)
const query = reactive({ dateRange: [], movieId: null, cinemaId: null, hallId: null, status: null, saleStatus: null })
const options = reactive({ movies: [], cinemas: [], halls: [] })

const dialogVisible = ref(false)
const submitting = ref(false)
const editingId = ref(null)
const formRef = ref(null)
const impact = ref(null)
const endTimeTouched = ref(false)
const form = reactive({
  movieId: null, cinemaId: null, hallId: null,
  startTime: null, endTime: null, price: 45,
  scheduleType: 1, languageVersion: '普通话', refundable: 1, changeable: 1, saleStatus: 1
})
const rules = {
  movieId: [{ required: true, message: '请选择电影', trigger: 'change' }],
  cinemaId: [{ required: true, message: '请选择影院', trigger: 'change' }],
  hallId: [{ required: true, message: '请选择影厅', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开场时间', trigger: 'change' }],
  price: [{ required: true, message: '请填写场次票价', trigger: 'blur' }]
}
const coreLocked = computed(() => Boolean(editingId.value && impact.value && impact.value.coreEditable === false))

function filterHalls(cinemaId) {
  return cinemaId ? options.halls.filter(h => h.cinemaId === cinemaId) : options.halls
}

function onFilterCinemaChange() {
  query.hallId = null
}

function onFormCinemaChange() {
  form.hallId = null
}

function selectedMovie() {
  return options.movies.find(m => m.id === form.movieId)
}

function autoEndTime() {
  const movie = selectedMovie()
  if (!form.startTime || !movie || !movie.duration) return
  const start = new Date(form.startTime.replace('T', ' ').replace(/-/g, '/'))
  if (Number.isNaN(start.getTime())) return
  const end = new Date(start.getTime() + (Number(movie.duration) + 15) * 60 * 1000)
  const pad = n => String(n).padStart(2, '0')
  form.endTime = `${end.getFullYear()}-${pad(end.getMonth() + 1)}-${pad(end.getDate())}T${pad(end.getHours())}:${pad(end.getMinutes())}:${pad(end.getSeconds())}`
}

function onFormMovieChange() {
  if (!editingId.value && !endTimeTouched.value) autoEndTime()
}

function onStartTimeChange() {
  if (!editingId.value && !endTimeTouched.value) autoEndTime()
}

function resetForm() {
  Object.assign(form, {
    movieId: null, cinemaId: null, hallId: null,
    startTime: null, endTime: null, price: 45,
    scheduleType: 1, languageVersion: '普通话', refundable: 1, changeable: 1, saleStatus: 1
  })
  editingId.value = null
  impact.value = null
  endTimeTouched.value = false
}

async function loadOptions() {
  try {
    const data = await getScheduleOptions()
    options.movies = data.movies || []
    options.cinemas = data.cinemas || []
    options.halls = data.halls || []
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function loadList() {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      movieId: query.movieId || undefined,
      cinemaId: query.cinemaId || undefined,
      hallId: query.hallId || undefined,
      dateFrom: query.dateRange?.[0] || undefined,
      dateTo: query.dateRange?.[1] || undefined,
      status: query.status ?? undefined,
      saleStatus: query.saleStatus ?? undefined
    }
    const data = await getAdminSchedules(params)
    list.value = data.records || []
    total.value = Number(data.total || 0)
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadSummary() {
  summaryLoading.value = true
  try {
    const data = await getAdminSchedules({ pageNum: 1, pageSize: 100 })
    const rows = data.records || []
    summary.total = Number(data.total || 0)
    summary.selling = rows.filter(r => r.status === 1 && r.saleStatus === 1).length
    summary.paused = rows.filter(r => r.saleStatus === 2 && r.status !== 4).length
    summary.orders = rows.reduce((sum, r) => sum + Number(r.orderCount || 0), 0)
  } catch (e) { /* 统一由响应拦截器提示 */ } finally {
    summaryLoading.value = false
  }
}

function refreshAll() {
  loadList()
  loadSummary()
}

function handleSearch() {
  pageNum.value = 1
  loadList()
}

function handleReset() {
  query.dateRange = []
  query.movieId = null
  query.cinemaId = null
  query.hallId = null
  query.status = null
  query.saleStatus = null
  handleSearch()
}

async function openCreate() {
  resetForm()
  dialogVisible.value = true
  await loadOptions()
}

async function openEdit(row) {
  resetForm()
  editingId.value = row.id
  try {
    const detail = await getScheduleImpact(row.id)
    impact.value = detail
    const movie = options.movies.find(m => m.id === detail.movieId)
    Object.assign(form, {
      movieId: detail.movieId,
      cinemaId: detail.cinemaId,
      hallId: detail.hallId,
      startTime: detail.startTime,
      endTime: detail.endTime,
      price: Number(detail.price),
      scheduleType: detail.scheduleType || 1,
      languageVersion: detail.languageVersion || '',
      refundable: detail.refundable ?? 1,
      changeable: detail.changeable ?? 1,
      saleStatus: detail.saleStatus || 1
    })
    // 若下拉选项尚未加载（如影院/影厅状态变化），补一次选项刷新
    if (!movie || !options.halls.some(h => h.id === detail.hallId)) await loadOptions()
    dialogVisible.value = true
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  submitting.value = true
  try {
    const payload = {
      movieId: form.movieId,
      cinemaId: form.cinemaId,
      hallId: form.hallId,
      startTime: form.startTime,
      endTime: form.endTime || undefined,
      price: form.price,
      scheduleType: form.scheduleType,
      languageVersion: form.languageVersion || undefined,
      refundable: form.refundable,
      changeable: form.changeable,
      saleStatus: form.saleStatus,
      reason: editingId.value ? '管理端编辑排片' : '管理端新增排片'
    }
    if (editingId.value) {
      await updateSchedule(editingId.value, payload)
      ElMessage.success('排片已更新')
    } else {
      await createSchedule(payload)
      ElMessage.success('排片已新增并生成座位矩阵')
    }
    dialogVisible.value = false
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示冲突原因 */ } finally {
    submitting.value = false
  }
}

async function changeSaleStatus(row, saleStatus) {
  const label = saleStatus === 2 ? '停售' : '恢复售票'
  try {
    await ElMessageBox.confirm(`确认${label}「${row.movieName} · ${dateTime(row.startTime)}」吗？${saleStatus === 2 ? '停售后将阻止新用户锁座下单，已有订单不受影响。' : ''}`, '状态变更确认', {
      type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  try {
    await patchScheduleStatus(row.id, { saleStatus })
    ElMessage.success(`已${label}`)
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function cancelSchedule(row) {
  try {
    await ElMessageBox.confirm(`确认取消「${row.movieName} · ${dateTime(row.startTime)}」吗？取消后不可恢复，且会同步停售。`, '危险操作二次确认', {
      type: 'warning', confirmButtonText: '确认取消', cancelButtonText: '返回', confirmButtonClass: 'el-button--danger'
    })
  } catch (e) {
    return
  }
  try {
    await patchScheduleStatus(row.id, { status: 4 })
    ElMessage.success('场次已取消')
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除「${row.movieName} · ${dateTime(row.startTime)}」吗？仅无订单、无占用座位的场次可删除。`, '危险操作二次确认', {
      type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger'
    })
  } catch (e) {
    return
  }
  try {
    await deleteSchedule(row.id)
    ElMessage.success('排片已删除')
    refreshAll()
  } catch (e) { /* 统一由响应拦截器提示 */ }
}

onMounted(() => {
  loadOptions()
  loadList()
  loadSummary()
})
</script>

<style scoped>
.sched-stat-grid { margin-bottom: 16px; }
.sched-time { font-weight: 600; }
.sched-sub { color: var(--text-muted-light); font-size: 11px; }
.sched-has-orders { color: var(--color-error); font-weight: 700; }
.sched-lock-tip { margin-bottom: 16px; }
.field-tip { width: 100%; font-size: 12px; color: var(--text-muted-light); line-height: 1.5; margin-top: 2px; }
.sched-form :deep(.el-input-number) { width: 100%; }
</style>
