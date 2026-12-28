<template>
  <div>
    <AdminPageHeader
      title="评价审核"
      description="审核用户发表的星级评价；通过后自动回写电影评分、评分人数并奖励积分"
    />

    <div class="admin-stat-grid review-stat-grid">
      <StatCard label="评价总数" :value="stats.total" color="#4F46E5" icon="ChatDotRound" :loading="loading" foot="全部评价" />
      <StatCard label="待审核" :value="stats.pending" color="#F59E0B" icon="Clock" :loading="loading" foot="等待通过或隐藏" />
      <StatCard label="已通过" :value="stats.approved" color="#22C55E" icon="CircleCheck" :loading="loading" foot="计入门票评分" />
    </div>

    <AdminTable
      v-model:pageNum="pageNum"
      v-model:pageSize="pageSize"
      :data="list"
      :columns="columns"
      :loading="tableLoading"
      :total="total"
      storage-key="admin_reviews"
      export-name="电影评价"
      :operation-width="200"
      @change="loadReviews"
      @refresh="loadAll"
    >
      <template #toolbar>
        <el-input v-model="query.keyword" placeholder="搜索内容/用户/电影" clearable style="width: 220px" @keyup.enter="handleSearch" />
        <el-select v-model="query.status" placeholder="审核状态" clearable style="width: 140px">
          <el-option label="待审核 / 隐藏" :value="0" />
          <el-option label="已通过" :value="1" />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </template>
      <template #col-rating="{ row }">
        <el-rate :model-value="row.rating" disabled size="small" />
      </template>
      <template #col-status="{ row }">
        <el-tag size="small" :type="row.status === 1 ? 'success' : 'warning'" effect="plain">
          {{ row.status === 1 ? '已通过' : '待审核' }}
        </el-tag>
      </template>
      <template #operation="{ row }">
        <el-button v-if="row.status !== 1" link type="success" @click="handleAudit(row, true)">通过</el-button>
        <el-button v-else link type="warning" @click="handleAudit(row, false)">下架</el-button>
        <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </AdminTable>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import StatCard from '@/components/admin/StatCard.vue'
import { getAdminReviewStats, getAdminReviews, auditAdminReview, deleteAdminReview } from '@/api/admin'

const loading = ref(false)
const tableLoading = ref(false)
const stats = reactive({ total: 0, pending: 0, approved: 0 })
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const query = reactive({ keyword: '', status: null })

const columns = [
  { prop: 'id', label: 'ID', width: 80 },
  { prop: 'movieTitle', label: '电影', minWidth: 160 },
  { prop: 'nickname', label: '用户', width: 150, formatter: (v, row) => v ? `${v}（${row.username || '-'}）` : (row.username || '-') },
  { prop: 'rating', label: '评分', width: 115 },
  { prop: 'content', label: '评价内容', minWidth: 260 },
  { prop: 'likeCount', label: '点赞', width: 80, align: 'right' },
  { prop: 'status', label: '状态', width: 100 },
  { prop: 'createTime', label: '发表时间', width: 165, formatter: v => (v ? String(v).replace('T', ' ').slice(0, 19) : '-') }
]

async function loadStats() {
  Object.assign(stats, await getAdminReviewStats())
}
async function loadReviews() {
  tableLoading.value = true
  try {
    const res = await getAdminReviews({ ...query, pageNum: pageNum.value, pageSize: pageSize.value })
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    tableLoading.value = false
  }
}
async function loadAll() {
  loading.value = true
  try { await Promise.all([loadStats(), loadReviews()]) } finally { loading.value = false }
}
function handleSearch() { pageNum.value = 1; loadReviews() }
function handleReset() { query.keyword = ''; query.status = null; handleSearch() }

async function handleAudit(row, approve) {
  await ElMessageBox.confirm(
    approve ? `确定通过「${row.movieTitle}」的这条评价？将回写电影评分并奖励 10 积分。` : `确定下架「${row.movieTitle}」的这条评价？`,
    '确认审核', { type: approve ? 'success' : 'warning' }
  )
  await auditAdminReview(row.id, approve)
  ElMessage.success(approve ? '审核通过，评分已更新' : '评价已下架')
  await loadAll()
}

async function handleDelete(row) {
  await ElMessageBox.confirm('确定删除这条评价？删除后不可恢复，电影评分将重新计算。', '确认删除', { type: 'warning' })
  await deleteAdminReview(row.id)
  ElMessage.success('评价已删除')
  await loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.review-stat-grid { margin-bottom: 16px; }
</style>
