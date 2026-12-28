<template>
  <div>
    <AdminPageHeader title="用户管理" description="查询账号、启用/禁用状态；危险操作需二次确认，接口权限由后端 /api/admin/** 兜底校验" />

    <AdminTable
      v-model:pageNum="pageNum"
      v-model:pageSize="pageSize"
      :data="users"
      :columns="columns"
      :loading="loading"
      :total="total"
      storage-key="admin_users"
      export-name="用户管理"
      :operation-width="120"
      @change="loadUsers"
      @refresh="loadUsers"
    >
      <template #toolbar>
        <el-input v-model="keyword" placeholder="搜索用户名 / 手机号 / 昵称" clearable style="width: 240px"
          @keyup.enter="handleSearch" />
        <el-select v-model="status" placeholder="账号状态" clearable style="width: 130px">
          <el-option label="正常" :value="1" />
          <el-option label="禁用" :value="0" />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
      </template>

      <template #col-roles="{ row }">
        <el-tag v-for="role in row.roles || []" :key="role" size="small" :type="role === 'ADMIN' ? 'danger' : 'info'"
          style="margin-right: 4px">
          {{ role === 'ADMIN' ? '管理员' : role === 'OPERATOR' ? '运营' : role === 'FINANCE' ? '财务' : '普通用户' }}
        </el-tag>
      </template>

      <template #col-status="{ row }">
        <el-switch
          :model-value="row.status === 1"
          :disabled="row.id === currentUserId"
          @change="(val) => toggleStatus(row, val)"
        />
      </template>

      <template #operation="{ row }">
        <el-button link type="primary" @click="showDetail(row)">查看</el-button>
      </template>
    </AdminTable>

    <el-dialog v-model="detailVisible" title="用户详情" width="480px">
      <el-descriptions v-if="current" :column="1" border>
        <el-descriptions-item label="ID">{{ current.id }}</el-descriptions-item>
        <el-descriptions-item label="用户名">{{ current.username }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ current.nickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ maskPhone(current.phone) }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ current.email || '-' }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ (current.roles || []).join('、') || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ current.status === 1 ? '正常' : '禁用' }}</el-descriptions-item>
        <el-descriptions-item label="注册时间">{{ dateTime(current.createTime) }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import { getAdminUsers, updateUserStatus } from '@/api/admin'
import { useUserStore } from '@/store/user'
import { maskPhone, dateTime } from '@/utils/format'

const userStore = useUserStore()
const currentUserId = computed(() => userStore.userInfo?.id)
const loading = ref(false)
const users = ref([])
const total = ref(0)
const keyword = ref('')
const status = ref(null)
const pageNum = ref(1)
const pageSize = ref(10)
const detailVisible = ref(false)
const current = ref(null)

const columns = [
  { prop: 'id', label: 'ID', width: 70, sortable: true, required: true },
  { prop: 'username', label: '用户名', width: 130 },
  { prop: 'nickname', label: '昵称', width: 120 },
  { prop: 'phone', label: '手机号', width: 140, formatter: (v) => maskPhone(v) },
  { prop: 'email', label: '邮箱', minWidth: 180 },
  { prop: 'roles', label: '角色', width: 150 },
  { prop: 'status', label: '状态', width: 100 },
  { prop: 'createTime', label: '注册时间', width: 170, formatter: (v) => dateTime(v), sortable: true }
]

function handleSearch() {
  pageNum.value = 1
  loadUsers()
}

async function loadUsers() {
  loading.value = true
  try {
    const data = await getAdminUsers({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: keyword.value || undefined,
      status: status.value
    })
    users.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    // 统一由响应拦截器提示（含 403 无权限）
  } finally {
    loading.value = false
  }
}

async function toggleStatus(row, enabled) {
  const nextStatus = enabled ? 1 : 0
  try {
    await ElMessageBox.confirm(
      `确认${nextStatus === 1 ? '启用' : '禁用'}账号「${row.username}」吗？`,
      '危险操作二次确认',
      { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }
    )
  } catch (e) {
    return
  }
  try {
    await updateUserStatus(row.id, nextStatus)
    row.status = nextStatus
    ElMessage.success(nextStatus === 1 ? '已启用账号' : '已禁用账号')
  } catch (e) {
    // 统一由响应拦截器提示
  }
}

function showDetail(row) {
  current.value = row
  detailVisible.value = true
}

onMounted(loadUsers)
</script>
