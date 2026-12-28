<template>
  <div>
    <AdminPageHeader title="优惠券活动" description="维护优惠券定义、发放状态与领取核销统计；已产生领取记录的券仅可修改非核心字段" />

    <!-- 汇总指标：由管理端分页接口前 100 条聚合 -->
    <div class="admin-stat-grid coupon-stat-grid">
      <StatCard label="优惠券总数" :value="summary.total" color="#4F46E5" icon="Discount" :loading="summaryLoading" foot="全部券定义" />
      <StatCard label="发放中" :value="summary.active" color="#22C55E" icon="Promotion" :loading="summaryLoading" foot="status = 发放中" />
      <StatCard label="累计领取" :value="summary.received" color="#F59E0B" icon="Tickets" :loading="summaryLoading" foot="received_count 合计" />
      <StatCard label="已领完" :value="summary.soldOut" color="#EF4444" icon="Warning" :loading="summaryLoading" foot="限量券领取达上限" />
    </div>

    <AdminTable
      v-model:pageNum="pageNum"
      v-model:pageSize="pageSize"
      :data="list"
      :columns="columns"
      :loading="loading"
      :total="total"
      storage-key="admin_coupons"
      export-name="优惠券活动"
      :operation-width="220"
      @change="loadList"
      @refresh="refreshAll"
    >
      <template #toolbar>
        <el-input v-model="query.keyword" placeholder="搜索优惠券名称" clearable style="width: 200px" @keyup.enter="handleSearch" />
        <el-select v-model="query.couponType" placeholder="券类型" clearable style="width: 120px">
          <el-option v-for="t in TYPE_OPTIONS" :key="t.value" :label="t.label" :value="t.value" />
        </el-select>
        <el-select v-model="query.status" placeholder="券状态" clearable style="width: 120px">
          <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
      </template>

      <template #actions>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新建优惠券
        </el-button>
      </template>

      <template #col-couponType="{ row }">
        <el-tag size="small" :type="TYPE_TAG[row.couponType] || 'info'">{{ TYPE_LABEL[row.couponType] || '未知' }}</el-tag>
      </template>

      <template #col-faceValue="{ row }">
        <b v-if="row.couponType === 2" class="ui-tabular">{{ Number(row.discountRate) }} 折</b>
        <b v-else class="ui-tabular">{{ amount(row.faceValue) }}</b>
      </template>

      <template #col-scopeType="{ row }">
        {{ SCOPE_LABEL[row.scopeType] || '全场通用' }}
        <span v-if="row.scopeType !== 1 && row.scopeIds" class="scope-ids">（{{ row.scopeIds }}）</span>
      </template>

      <template #col-validType="{ row }">
        <span v-if="row.validType === 2">领取后 {{ row.validDays }} 天内有效</span>
        <span v-else>{{ date(row.startTime) }} ~ {{ date(row.endTime) }}</span>
      </template>

      <template #col-receivedCount="{ row }">
        <span class="ui-tabular">{{ row.receivedCount }} / {{ row.totalCount === 0 ? '不限' : row.totalCount }}</span>
      </template>

      <template #col-status="{ row }">
        <el-tag size="small" :type="STATUS_TAG[row.status] || 'info'">{{ STATUS_LABEL[row.status] || '未知' }}</el-tag>
      </template>

      <template #operation="{ row }">
        <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
        <el-button link type="primary" @click="openStats(row)">统计</el-button>
        <el-button v-if="row.status === 1" link type="warning" @click="changeStatus(row, 2)">停发</el-button>
        <el-button v-else-if="row.status === 2 || row.status === 3" link type="success" @click="changeStatus(row, 1)">发放</el-button>
        <el-button v-if="row.receivedCount === 0" link type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </AdminTable>

    <!-- 新建 / 编辑 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑优惠券' : '新建优惠券'" width="680px" :close-on-click-modal="false">
      <el-alert v-if="coreLocked" type="warning" :closable="false" show-icon class="core-lock-tip"
        title="该券已产生领取记录，类型、面值/折扣、门槛、适用范围与有效期已锁定，仅可修改名称、说明、发放总量与状态" />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" class="coupon-form">
        <el-form-item label="券名称" prop="name">
          <el-input v-model="form.name" placeholder="如：新用户满50减10" maxlength="100" show-word-limit />
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="券类型" prop="couponType">
              <el-select v-model="form.couponType" :disabled="coreLocked" style="width: 100%">
                <el-option v-for="t in TYPE_OPTIONS" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.couponType === 2" label="折扣率" prop="discountRate">
              <el-input-number v-model="form.discountRate" :disabled="coreLocked" :min="0.1" :max="9.9" :step="0.5"
                :precision="2" style="width: 100%" />
            </el-form-item>
            <el-form-item v-else label="券面值" prop="faceValue">
              <el-input-number v-model="form.faceValue" :disabled="coreLocked" :min="0.01" :max="99999" :step="1"
                :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="使用门槛" prop="minAmount">
              <el-input-number v-model="form.minAmount" :disabled="coreLocked" :min="0" :max="99999" :step="10"
                :precision="2" style="width: 100%" />
              <div class="field-tip">0 表示无门槛</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.couponType === 2" label="最高优惠" prop="maxDiscount">
              <el-input-number v-model="form.maxDiscount" :disabled="coreLocked" :min="0" :max="99999" :step="5"
                :precision="2" :value-on-clear="null" placeholder="不填则不封顶" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="适用范围" prop="scopeType">
              <el-select v-model="form.scopeType" :disabled="coreLocked" style="width: 100%">
                <el-option v-for="s in SCOPE_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.scopeType !== 1" label="范围 ID" prop="scopeIds">
              <el-input v-model="form.scopeIds" :disabled="coreLocked" :placeholder="scopePlaceholder" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="发放总量" prop="totalCount">
              <el-input-number v-model="form.totalCount" :min="0" :max="1000000" :step="10" style="width: 100%" />
              <div class="field-tip">0 表示不限量；不能小于已领取数量</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="每人限领" prop="perUserLimit">
              <el-input-number v-model="form.perUserLimit" :min="1" :max="100" :step="1" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="有效期类型" prop="validType">
              <el-radio-group v-model="form.validType" :disabled="coreLocked">
                <el-radio :value="1">固定起止时间</el-radio>
                <el-radio :value="2">领取后 N 天</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.validType === 2" label="有效天数" prop="validDays">
              <el-input-number v-model="form.validDays" :disabled="coreLocked" :min="1" :max="3650" :step="1" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="领取开始" prop="startTime">
              <el-date-picker v-model="form.startTime" :disabled="coreLocked" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="领取开放时间" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="领取/券截止" prop="endTime">
              <el-date-picker v-model="form.endTime" :disabled="coreLocked" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="结束时间" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="券状态" prop="status">
          <el-select v-model="form.status" style="width: 180px">
            <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="使用说明" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="2" maxlength="500" show-word-limit
            placeholder="展示在券面上的使用说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 领取 / 核销统计 -->
    <el-dialog v-model="statsVisible" title="优惠券统计" width="480px">
      <el-descriptions v-if="stats" :column="2" border>
        <el-descriptions-item label="券名称" :span="2">{{ stats.name }}</el-descriptions-item>
        <el-descriptions-item label="发放总量">{{ stats.totalCount === 0 ? '不限量' : stats.totalCount }}</el-descriptions-item>
        <el-descriptions-item label="已领取">{{ stats.receivedCount }}</el-descriptions-item>
        <el-descriptions-item label="已核销">{{ stats.usedCount }}</el-descriptions-item>
        <el-descriptions-item label="未使用">{{ stats.unusedCount }}</el-descriptions-item>
        <el-descriptions-item label="已过期">{{ stats.expiredCount }}</el-descriptions-item>
        <el-descriptions-item label="核销率">{{ stats.usedCount }} / {{ stats.receivedCount }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import StatCard from '@/components/admin/StatCard.vue'
import {
  getAdminCoupons, createAdminCoupon, updateAdminCoupon, updateAdminCouponStatus,
  deleteAdminCoupon, getAdminCouponStats
} from '@/api/admin'
import { amount, date, dateTime } from '@/utils/format'

const TYPE_OPTIONS = [
  { value: 1, label: '满减券' },
  { value: 2, label: '折扣券' },
  { value: 3, label: '代金券' },
  { value: 4, label: '限时券' }
]
const TYPE_LABEL = { 1: '满减券', 2: '折扣券', 3: '代金券', 4: '限时券' }
const TYPE_TAG = { 1: 'danger', 2: 'warning', 3: 'success', 4: 'primary' }
const STATUS_OPTIONS = [
  { value: 0, label: '草稿' },
  { value: 1, label: '发放中' },
  { value: 2, label: '已停发' },
  { value: 3, label: '已结束' }
]
const STATUS_LABEL = { 0: '草稿', 1: '发放中', 2: '已停发', 3: '已结束' }
const STATUS_TAG = { 0: 'info', 1: 'success', 2: 'warning', 3: 'info' }
const SCOPE_OPTIONS = [
  { value: 1, label: '全场通用' },
  { value: 2, label: '指定电影' },
  { value: 3, label: '指定影院' },
  { value: 4, label: '指定场次' }
]
const SCOPE_LABEL = { 1: '全场通用', 2: '指定电影', 3: '指定影院', 4: '指定场次' }
const SCOPE_PLACEHOLDER = {
  2: '电影 ID，多个逗号分隔，如：1,2',
  3: '影院 ID，多个逗号分隔，如：1',
  4: '场次 ID，多个逗号分隔，如：11,12'
}

const loading = ref(false)
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const query = reactive({ keyword: '', couponType: null, status: null })

const summaryLoading = ref(false)
const summary = reactive({ total: 0, active: 0, received: 0, soldOut: 0 })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const coreLocked = ref(false)
const formRef = ref()
const form = reactive(emptyForm())

const statsVisible = ref(false)
const stats = ref(null)

const scopePlaceholder = computed(() => SCOPE_PLACEHOLDER[form.scopeType] || '')

const columns = [
  { prop: 'id', label: 'ID', width: 64, sortable: true, required: true },
  { prop: 'name', label: '券名称', minWidth: 150 },
  { prop: 'couponType', label: '类型', width: 90 },
  { prop: 'faceValue', label: '面值 / 折扣', width: 110 },
  { prop: 'minAmount', label: '使用门槛', width: 100, formatter: (v) => Number(v) > 0 ? `满${Number(v)}元` : '无门槛' },
  { prop: 'scopeType', label: '适用范围', minWidth: 130 },
  { prop: 'validType', label: '有效期', minWidth: 190 },
  { prop: 'receivedCount', label: '领取 / 总量', width: 120 },
  { prop: 'status', label: '状态', width: 92 },
  { prop: 'createTime', label: '创建时间', width: 165, formatter: (v) => dateTime(v) }
]

const rules = {
  name: [{ required: true, message: '请输入优惠券名称', trigger: 'blur' }],
  couponType: [{ required: true, message: '请选择券类型', trigger: 'change' }],
  faceValue: [{ required: true, message: '请输入券面值', trigger: 'change' }],
  discountRate: [{ required: true, message: '请输入折扣率', trigger: 'change' }],
  scopeType: [{ required: true, message: '请选择适用范围', trigger: 'change' }],
  validType: [{ required: true, message: '请选择有效期类型', trigger: 'change' }],
  validDays: [{ required: true, message: '请输入有效天数', trigger: 'change' }]
}

function emptyForm() {
  const now = new Date()
  const end = new Date(now.getTime() + 365 * 24 * 3600 * 1000)
  return {
    name: '',
    couponType: 1,
    faceValue: 10,
    discountRate: 8.5,
    minAmount: 0,
    maxDiscount: null,
    scopeType: 1,
    scopeIds: '',
    totalCount: 100,
    perUserLimit: 1,
    validType: 1,
    startTime: toLocalString(now),
    endTime: toLocalString(end),
    validDays: 7,
    status: 1,
    description: ''
  }
}

function toLocalString(d) {
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

function handleSearch() {
  pageNum.value = 1
  loadList()
}

async function loadList() {
  loading.value = true
  try {
    const data = await getAdminCoupons({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: query.keyword || undefined,
      couponType: query.couponType ?? undefined,
      status: query.status ?? undefined
    })
    list.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    // 统一由响应拦截器提示（含 403 无权限）
  } finally {
    loading.value = false
  }
}

async function loadSummary() {
  summaryLoading.value = true
  try {
    const data = await getAdminCoupons({ pageNum: 1, pageSize: 100 })
    const rows = data.records || []
    summary.total = data.total || rows.length
    summary.active = rows.filter(r => r.status === 1).length
    summary.received = rows.reduce((sum, r) => sum + Number(r.receivedCount || 0), 0)
    summary.soldOut = rows.filter(r => Number(r.totalCount) > 0 && Number(r.receivedCount) >= Number(r.totalCount)).length
  } catch (e) {
    // 静默失败，不影响列表
  } finally {
    summaryLoading.value = false
  }
}

function refreshAll() {
  loadList()
  loadSummary()
}

function openCreate() {
  editingId.value = null
  coreLocked.value = false
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  coreLocked.value = Number(row.receivedCount || 0) > 0
  Object.assign(form, {
    name: row.name || '',
    couponType: row.couponType,
    faceValue: row.couponType === 2 ? 0 : Number(row.faceValue || 0),
    discountRate: row.discountRate != null ? Number(row.discountRate) : 8.5,
    minAmount: Number(row.minAmount || 0),
    maxDiscount: row.maxDiscount != null ? Number(row.maxDiscount) : null,
    scopeType: row.scopeType || 1,
    scopeIds: row.scopeIds || '',
    totalCount: Number(row.totalCount || 0),
    perUserLimit: Number(row.perUserLimit || 1),
    validType: row.validType || 1,
    startTime: row.startTime ? String(row.startTime).replace(' ', 'T').slice(0, 19) : null,
    endTime: row.endTime ? String(row.endTime).replace(' ', 'T').slice(0, 19) : null,
    validDays: row.validDays != null ? Number(row.validDays) : 7,
    status: row.status ?? 1,
    description: row.description || ''
  })
  dialogVisible.value = true
}

function buildPayload() {
  const isDiscount = form.couponType === 2
  return {
    name: form.name,
    couponType: form.couponType,
    faceValue: isDiscount ? 0 : form.faceValue,
    discountRate: isDiscount ? form.discountRate : null,
    minAmount: form.minAmount ?? 0,
    maxDiscount: isDiscount ? (form.maxDiscount == null || form.maxDiscount === '' ? null : form.maxDiscount) : null,
    scopeType: form.scopeType,
    scopeIds: form.scopeType === 1 ? null : (form.scopeIds || null),
    totalCount: form.totalCount ?? 0,
    perUserLimit: form.perUserLimit ?? 1,
    validType: form.validType,
    startTime: form.startTime || null,
    endTime: form.endTime || null,
    validDays: form.validType === 2 ? form.validDays : null,
    status: form.status,
    description: form.description || null
  }
}

async function submitForm() {
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    const payload = buildPayload()
    if (editingId.value) {
      await updateAdminCoupon(editingId.value, payload)
      ElMessage.success('优惠券已更新')
    } else {
      await createAdminCoupon(payload)
      ElMessage.success('优惠券已创建')
    }
    dialogVisible.value = false
    refreshAll()
  } catch (e) {
    // 统一由响应拦截器提示（如已产生领取记录的字段锁定）
  } finally {
    saving.value = false
  }
}

async function changeStatus(row, status) {
  const label = status === 2 ? '停发' : '恢复发放'
  try {
    await ElMessageBox.confirm(`确认${label}优惠券「${row.name}」吗？`, '状态变更确认', {
      type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  try {
    await updateAdminCouponStatus(row.id, status)
    ElMessage.success(`已${label}`)
    refreshAll()
  } catch (e) {
    // 统一由响应拦截器提示
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除优惠券「${row.name}」吗？仅未产生领取记录的券可删除，删除后不可恢复。`, '危险操作二次确认', {
      type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger'
    })
  } catch (e) {
    return
  }
  try {
    await deleteAdminCoupon(row.id)
    ElMessage.success('优惠券已删除')
    refreshAll()
  } catch (e) {
    // 统一由响应拦截器提示
  }
}

async function openStats(row) {
  try {
    stats.value = await getAdminCouponStats(row.id)
    statsVisible.value = true
  } catch (e) {
    // 统一由响应拦截器提示
  }
}

onMounted(() => {
  loadList()
  loadSummary()
})
</script>

<style scoped>
.coupon-stat-grid { margin-bottom: 16px; }
.scope-ids { color: var(--text-secondary-light); font-size: 12px; }
.core-lock-tip { margin-bottom: 16px; }
.field-tip { width: 100%; font-size: 12px; color: var(--text-muted-light); line-height: 1.5; margin-top: 2px; }
.coupon-form :deep(.el-input-number) { width: 100%; }
</style>
