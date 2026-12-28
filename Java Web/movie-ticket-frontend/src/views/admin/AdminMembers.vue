<template>
  <div>
    <AdminPageHeader
      title="会员与积分"
      description="维护会员等级权益、查看积分账户与流水，支持管理员手工调分与等级设置"
    />

    <div class="admin-stat-grid member-stat-grid">
      <StatCard label="会员等级" :value="overview.levelCount" color="#4F46E5" icon="Medal" :loading="loading" foot="启用/禁用等级规则" />
      <StatCard label="有积分会员" :value="overview.memberUserCount" color="#7C3AED" icon="User" :loading="loading" foot="积分余额 > 0" />
      <StatCard label="积分总余额" :value="overview.totalBalance" color="#F59E0B" icon="Coin" :loading="loading" foot="全部账户可用积分" />
      <StatCard label="积分流水" :value="overview.pointRecordCount" color="#22C55E" icon="Document" :loading="loading" foot="累计变动记录" />
    </div>

    <el-tabs v-model="activeTab" class="member-tabs">
      <!-- ---------------- 会员用户 ---------------- -->
      <el-tab-pane label="会员用户" name="users">
        <AdminTable
          v-model:pageNum="userPageNum"
          v-model:pageSize="userPageSize"
          :data="userList"
          :columns="userColumns"
          :loading="userLoading"
          :total="userTotal"
          storage-key="admin_members"
          export-name="会员用户"
          :operation-width="220"
          @change="loadUsers"
          @refresh="loadAll"
        >
          <template #toolbar>
            <el-input v-model="userQuery.keyword" placeholder="搜索用户名/昵称/手机号" clearable style="width: 220px" @keyup.enter="handleUserSearch" />
            <el-select v-model="userQuery.levelId" placeholder="会员等级" clearable style="width: 150px">
              <el-option v-for="lv in levels" :key="lv.id" :label="lv.name" :value="lv.id" />
            </el-select>
            <el-button type="primary" @click="handleUserSearch">查询</el-button>
            <el-button @click="handleUserReset">重置</el-button>
          </template>
          <template #col-levelName="{ row }">
            <el-tag v-if="row.levelName" :type="row.levelCode === 'DIAMOND' ? 'warning' : row.levelCode === 'GOLD' ? 'success' : 'primary'" effect="plain" size="small">
              {{ row.levelName }}
            </el-tag>
            <span v-else class="cell-sub">未设置</span>
          </template>
          <template #operation="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button link type="primary" @click="openAdjust(row)">调分</el-button>
            <el-button link @click="openSetLevel(row)">设等级</el-button>
          </template>
        </AdminTable>
      </el-tab-pane>

      <!-- ---------------- 等级规则 ---------------- -->
      <el-tab-pane label="等级规则" name="levels">
        <AdminTable
          :data="levels"
          :columns="levelColumns"
          :loading="levelLoading"
          :total="levels.length"
          :show-pagination="false"
          :show-export="false"
          storage-key="admin_member_levels"
          export-name="会员等级"
          :operation-width="190"
          @refresh="loadLevels"
        >
          <template #toolbar>
            <el-button type="primary" @click="openLevelDialog()">
              <el-icon><Plus /></el-icon>新增等级
            </el-button>
          </template>
          <template #col-discountRate="{ row }">
            {{ row.discountRate == null ? '-' : `${row.discountRate} 折` }}
          </template>
          <template #col-status="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
          <template #operation="{ row }">
            <el-button link type="primary" @click="openLevelDialog(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleLevelStatus(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
          </template>
        </AdminTable>
      </el-tab-pane>

      <!-- ---------------- 积分流水 ---------------- -->
      <el-tab-pane label="积分流水" name="records">
        <AdminTable
          v-model:pageNum="recordPageNum"
          v-model:pageSize="recordPageSize"
          :data="recordList"
          :columns="recordColumns"
          :loading="recordLoading"
          :total="recordTotal"
          storage-key="admin_point_records"
          export-name="积分流水"
          @change="loadRecords"
          @refresh="loadRecords"
        >
          <template #toolbar>
            <el-input v-model.number="recordQuery.userId" placeholder="用户 ID" clearable style="width: 140px" @keyup.enter="loadRecords" />
            <el-select v-model="recordQuery.changeType" placeholder="变动类型" clearable style="width: 150px">
              <el-option label="获取" :value="1" />
              <el-option label="消耗" :value="2" />
              <el-option label="过期" :value="3" />
              <el-option label="退款扣回" :value="4" />
            </el-select>
            <el-button type="primary" @click="loadRecords">查询</el-button>
          </template>
          <template #col-changeValue="{ row }">
            <span :class="row.changeValue > 0 ? 'point-up' : 'point-down'">
              {{ row.changeValue > 0 ? '+' : '' }}{{ row.changeValue }}
            </span>
          </template>
        </AdminTable>
      </el-tab-pane>
    </el-tabs>

    <!-- 手工调分 -->
    <el-dialog v-model="adjustVisible" title="手工调整积分" width="460px" :close-on-click-modal="false">
      <div class="dialog-meta">用户：{{ adjustUser?.nickname || adjustUser?.username }}（ID {{ adjustUser?.userId }}）· 当前余额 {{ adjustUser?.balance ?? 0 }}</div>
      <el-form :model="adjustForm" label-width="90px">
        <el-form-item label="积分变动">
          <el-input-number v-model="adjustForm.changeValue" :min="-100000" :max="100000" :step="10" controls-position="right" style="width: 100%" />
          <div class="field-tip">正数表示发放积分，负数表示扣减积分</div>
        </el-form-item>
        <el-form-item label="调整原因" required>
          <el-input v-model="adjustForm.remark" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="请填写调分原因，将写入积分流水" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAdjust">确定调整</el-button>
      </template>
    </el-dialog>

    <!-- 设置会员等级 -->
    <el-dialog v-model="levelSetVisible" title="设置会员等级" width="420px" :close-on-click-modal="false">
      <div class="dialog-meta">用户：{{ levelSetUser?.nickname || levelSetUser?.username }}</div>
      <el-form label-width="90px">
        <el-form-item label="目标等级">
          <el-select v-model="targetLevelId" placeholder="请选择等级" style="width: 100%">
            <el-option v-for="lv in levels.filter(l => l.status === 1)" :key="lv.id" :label="`${lv.name}（${lv.discountRate} 折）`" :value="lv.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="levelSetVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitSetLevel">确定</el-button>
      </template>
    </el-dialog>

    <!-- 会员详情 -->
    <el-dialog v-model="detailVisible" :title="`会员详情 · ${detailUser?.nickname || detailUser?.username || ''}`" width="720px">
      <div v-if="detailUser" class="detail-cards">
        <div class="detail-card"><span>会员等级</span><strong>{{ detailUser.levelName || '未设置' }}</strong></div>
        <div class="detail-card"><span>积分余额</span><strong>{{ detailUser.balance }}</strong></div>
        <div class="detail-card"><span>累计获取</span><strong class="point-up">{{ detailUser.totalEarned }}</strong></div>
        <div class="detail-card"><span>累计消耗</span><strong class="point-down">{{ detailUser.totalUsed }}</strong></div>
        <div class="detail-card"><span>成长值</span><strong>{{ detailUser.growthValue }}</strong></div>
        <div class="detail-card"><span>累计消费</span><strong>¥{{ detailUser.totalAmount }}</strong></div>
      </div>
      <h4 class="detail-subtitle">最近积分流水</h4>
      <el-table :data="detail.records || []" border size="small" empty-text="暂无积分流水">
        <el-table-column prop="createTime" label="时间" width="165" :formatter="v => fmtTime(v)" />
        <el-table-column prop="changeType" label="类型" width="90" :formatter="v => changeTypeLabel(v)" />
        <el-table-column prop="changeValue" label="变动" width="90" align="right" />
        <el-table-column prop="balanceAfter" label="变动后余额" width="110" align="right" />
        <el-table-column prop="bizType" label="业务类型" width="140" />
        <el-table-column prop="remark" label="说明" min-width="160" show-overflow-tooltip />
      </el-table>
    </el-dialog>

    <!-- 等级规则编辑 -->
    <el-dialog v-model="levelDialogVisible" :title="levelForm.id ? '编辑会员等级' : '新增会员等级'" width="600px" :close-on-click-modal="false">
      <el-form :model="levelForm" label-width="110px" class="level-form">
        <el-form-item label="等级编码" required><el-input v-model="levelForm.code" maxlength="30" placeholder="如 PLATINUM" /></el-form-item>
        <el-form-item label="等级名称" required><el-input v-model="levelForm.name" maxlength="50" placeholder="如 白金会员" /></el-form-item>
        <el-form-item label="等级数值" required><el-input-number v-model="levelForm.levelValue" :min="1" :max="99" /></el-form-item>
        <el-form-item label="成长值下限"><el-input-number v-model="levelForm.minGrowth" :min="0" :max="1000000" /></el-form-item>
        <el-form-item label="累计消费下限"><el-input-number v-model="levelForm.minAmount" :min="0" :precision="2" :max="10000000" /></el-form-item>
        <el-form-item label="订单数下限"><el-input-number v-model="levelForm.minOrders" :min="0" :max="100000" /></el-form-item>
        <el-form-item label="购票折扣" required><el-input-number v-model="levelForm.discountRate" :min="0.1" :max="10" :precision="2" /></el-form-item>
        <el-form-item label="积分倍率"><el-input-number v-model="levelForm.pointRate" :min="0" :precision="2" :max="100" /></el-form-item>
        <el-form-item label="权益说明"><el-input v-model="levelForm.benefits" type="textarea" :rows="2" maxlength="500" placeholder="多个权益以中文分号分隔" /></el-form-item>
        <el-form-item label="显示排序"><el-input-number v-model="levelForm.sort" :min="0" :max="999" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="levelDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitLevel">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import StatCard from '@/components/admin/StatCard.vue'
import {
  getAdminMemberOverview, getAdminMemberLevels, createAdminMemberLevel, updateAdminMemberLevel,
  patchAdminMemberLevelStatus, getAdminMemberUsers, getAdminMemberDetail, patchAdminMemberLevel,
  adjustAdminMemberPoints, getAdminPointRecords
} from '@/api/admin'

const activeTab = ref('users')
const loading = ref(false)
const submitting = ref(false)
const overview = reactive({ levelCount: 0, memberUserCount: 0, totalBalance: 0, totalEarned: 0, totalUsed: 0, pointRecordCount: 0 })

const userColumns = [
  { prop: 'userId', label: '用户 ID', width: 90 },
  { prop: 'username', label: '用户名', minWidth: 140 },
  { prop: 'nickname', label: '昵称', minWidth: 130 },
  { prop: 'levelName', label: '会员等级', width: 120 },
  { prop: 'balance', label: '积分余额', width: 105, align: 'right' },
  { prop: 'totalEarned', label: '累计获取', width: 105, align: 'right' },
  { prop: 'growthValue', label: '成长值', width: 100, align: 'right' },
  { prop: 'totalAmount', label: '累计消费', width: 115, align: 'right', formatter: v => `¥${v || 0}` },
  { prop: 'totalOrders', label: '有效订单', width: 100, align: 'right' },
  { prop: 'status', label: '账号状态', width: 95, formatter: v => (v === 1 ? '正常' : '禁用') }
]
const levelColumns = [
  { prop: 'levelValue', label: '等级', width: 70, align: 'right' },
  { prop: 'name', label: '等级名称', minWidth: 130 },
  { prop: 'code', label: '编码', width: 130 },
  { prop: 'minGrowth', label: '成长值下限', width: 110, align: 'right' },
  { prop: 'minAmount', label: '消费下限', width: 110, align: 'right', formatter: v => `¥${v || 0}` },
  { prop: 'discountRate', label: '购票折扣', width: 100 },
  { prop: 'pointRate', label: '积分倍率', width: 100 },
  { prop: 'userCount', label: '用户数', width: 90, align: 'right' },
  { prop: 'benefits', label: '权益说明', minWidth: 220 },
  { prop: 'status', label: '状态', width: 90 }
]
const recordColumns = [
  { prop: 'id', label: '流水 ID', width: 90 },
  { prop: 'userId', label: '用户 ID', width: 90 },
  { prop: 'changeType', label: '变动类型', width: 100, formatter: v => changeTypeLabel(v) },
  { prop: 'changeValue', label: '变动积分', width: 100, align: 'right' },
  { prop: 'balanceAfter', label: '变动后余额', width: 110, align: 'right' },
  { prop: 'bizType', label: '业务类型', width: 150 },
  { prop: 'bizNo', label: '业务编号', minWidth: 190 },
  { prop: 'remark', label: '说明', minWidth: 180 },
  { prop: 'createTime', label: '时间', width: 165, formatter: v => fmtTime(v) }
]

const userList = ref([])
const userTotal = ref(0)
const userLoading = ref(false)
const userPageNum = ref(1)
const userPageSize = ref(10)
const userQuery = reactive({ keyword: '', levelId: null })

const levels = ref([])
const levelLoading = ref(false)

const recordList = ref([])
const recordTotal = ref(0)
const recordLoading = ref(false)
const recordPageNum = ref(1)
const recordPageSize = ref(10)
const recordQuery = reactive({ userId: null, changeType: null })

const adjustVisible = ref(false)
const adjustUser = ref(null)
const adjustForm = reactive({ changeValue: 10, remark: '' })
const levelSetVisible = ref(false)
const levelSetUser = ref(null)
const targetLevelId = ref(null)
const detailVisible = ref(false)
const detailUser = ref(null)
const detail = reactive({ records: [] })
const levelDialogVisible = ref(false)
const levelForm = reactive({})

function fmtTime(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }
function changeTypeLabel(v) { return { 1: '获取', 2: '消耗', 3: '过期', 4: '退款扣回' }[v] || '-' }

async function loadOverview() {
  Object.assign(overview, await getAdminMemberOverview())
}
async function loadLevels() {
  levelLoading.value = true
  try { levels.value = await getAdminMemberLevels() } finally { levelLoading.value = false }
}
async function loadUsers() {
  userLoading.value = true
  try {
    const res = await getAdminMemberUsers({ ...userQuery, pageNum: userPageNum.value, pageSize: userPageSize.value })
    userList.value = res.records || []
    userTotal.value = res.total || 0
  } finally { userLoading.value = false }
}
async function loadRecords() {
  recordLoading.value = true
  try {
    const res = await getAdminPointRecords({ ...recordQuery, pageNum: recordPageNum.value, pageSize: recordPageSize.value })
    recordList.value = res.records || []
    recordTotal.value = res.total || 0
  } finally { recordLoading.value = false }
}
async function loadAll() {
  loading.value = true
  try { await Promise.all([loadOverview(), loadLevels(), loadUsers(), loadRecords()]) } finally { loading.value = false }
}
function handleUserSearch() { userPageNum.value = 1; loadUsers() }
function handleUserReset() { userQuery.keyword = ''; userQuery.levelId = null; handleUserSearch() }

function openAdjust(row) {
  adjustUser.value = row
  adjustForm.changeValue = 10
  adjustForm.remark = ''
  adjustVisible.value = true
}
async function submitAdjust() {
  if (!adjustForm.remark?.trim()) { ElMessage.warning('请填写调整原因'); return }
  if (!adjustForm.changeValue) { ElMessage.warning('积分变动不能为 0'); return }
  submitting.value = true
  try {
    const res = await adjustAdminMemberPoints({ userId: adjustUser.value.userId, ...adjustForm })
    ElMessage.success(`调分成功，当前余额 ${res.balance}`)
    adjustVisible.value = false
    await loadAll()
  } finally { submitting.value = false }
}

function openSetLevel(row) {
  levelSetUser.value = row
  targetLevelId.value = row.memberLevelId || levels.value.find(l => l.status === 1)?.id || null
  levelSetVisible.value = true
}
async function submitSetLevel() {
  if (!targetLevelId.value) { ElMessage.warning('请选择目标等级'); return }
  submitting.value = true
  try {
    await patchAdminMemberLevel(levelSetUser.value.userId, targetLevelId.value)
    ElMessage.success('会员等级已更新')
    levelSetVisible.value = false
    await loadAll()
  } finally { submitting.value = false }
}

async function openDetail(row) {
  detailUser.value = row
  detail.records = []
  detailVisible.value = true
  const res = await getAdminMemberDetail(row.userId)
  detail.records = res.pointRecords || []
}

function openLevelDialog(row) {
  Object.assign(levelForm, row ? { ...row } : {
    code: '', name: '', levelValue: 1, minGrowth: 0, minAmount: 0, minOrders: 0,
    discountRate: 10, pointRate: 1, refundFeeWaive: 0, priorityBooking: 0,
    benefits: '', sort: 0, status: 1
  })
  delete levelForm.userCount
  delete levelForm.createTime
  delete levelForm.updateTime
  levelDialogVisible.value = true
}
async function submitLevel() {
  submitting.value = true
  try {
    if (levelForm.id) await updateAdminMemberLevel(levelForm.id, levelForm)
    else await createAdminMemberLevel(levelForm)
    ElMessage.success('等级规则已保存')
    levelDialogVisible.value = false
    await loadAll()
  } finally { submitting.value = false }
}
async function toggleLevelStatus(row) {
  const next = row.status === 1 ? 0 : 1
  await ElMessageBox.confirm(`确定${next === 1 ? '启用' : '禁用'}等级「${row.name}」？`,
    '确认操作', { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' })
  await patchAdminMemberLevelStatus(row.id, next)
  ElMessage.success('等级状态已更新')
  await loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.member-stat-grid { margin-bottom: 16px; }
.member-tabs :deep(.el-tabs__header) { margin-bottom: 16px; }
.cell-sub { color: var(--text-muted-light); font-size: 12px; }
.field-tip { font-size: 12px; color: var(--text-muted-light); margin-top: 4px; }
.dialog-meta { margin-bottom: 14px; padding: 8px 12px; border-radius: 8px; background: var(--ui-primary-soft, #232A4D); color: var(--admin-text); font-size: 13px; }
.point-up { color: #22C55E; font-weight: 700; }
.point-down { color: #F87171; font-weight: 700; }
.detail-cards { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin-bottom: 18px; }
.detail-card { padding: 12px 14px; border-radius: 10px; background: var(--ui-surface, #141D2F); border: 1px solid var(--admin-border, #26324A); display: flex; flex-direction: column; gap: 4px; }
.detail-card span { font-size: 12px; color: var(--text-muted-light); }
.detail-card strong { font-size: 18px; color: var(--admin-text); }
.detail-subtitle { margin: 0 0 10px; font-size: 14px; color: var(--admin-text); }
.level-form :deep(.el-form-item) { margin-bottom: 14px; }
</style>
