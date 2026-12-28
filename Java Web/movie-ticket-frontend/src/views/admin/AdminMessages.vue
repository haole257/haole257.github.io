<template>
  <div>
    <AdminPageHeader
      title="消息通知"
      description="查看订单、支付、退票与系统消息，支持向指定用户或全体用户推送站内通知"
    />

    <div class="admin-stat-grid message-stat-grid">
      <StatCard label="消息总数" :value="stats.total" color="#4F46E5" icon="Bell" :loading="loading" foot="全部站内消息" />
      <StatCard label="未读消息" :value="stats.unread" color="#F59E0B" icon="Message" :loading="loading" foot="待用户查阅" />
      <StatCard label="已读消息" :value="stats.read" color="#22C55E" icon="CircleCheck" :loading="loading" foot="已完成阅读" />
    </div>

    <AdminTable
      v-model:pageNum="pageNum"
      v-model:pageSize="pageSize"
      :data="list"
      :columns="columns"
      :loading="tableLoading"
      :total="total"
      storage-key="admin_messages"
      export-name="消息通知"
      :operation-width="120"
      @change="loadMessages"
      @refresh="loadAll"
    >
      <template #toolbar>
        <el-input v-model="query.keyword" placeholder="搜索标题/内容/用户/业务号" clearable style="width: 230px" @keyup.enter="handleSearch" />
        <el-select v-model="query.msgType" placeholder="消息类型" clearable style="width: 140px">
          <el-option label="订单通知" :value="1" />
          <el-option label="支付通知" :value="2" />
          <el-option label="退票通知" :value="3" />
          <el-option label="系统消息" :value="4" />
        </el-select>
        <el-select v-model="query.isRead" placeholder="阅读状态" clearable style="width: 120px">
          <el-option label="未读" :value="0" />
          <el-option label="已读" :value="1" />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
        <el-button type="success" @click="sendVisible = true">
          <el-icon><Promotion /></el-icon>发送消息
        </el-button>
      </template>
      <template #col-msgType="{ row }">
        <el-tag size="small" effect="plain" :type="row.msgType === 3 ? 'warning' : row.msgType === 2 ? 'success' : 'primary'">
          {{ typeLabel(row.msgType) }}
        </el-tag>
      </template>
      <template #col-isRead="{ row }">
        <el-tag size="small" :type="row.isRead === 1 ? 'success' : 'warning'" effect="plain">
          {{ row.isRead === 1 ? '已读' : '未读' }}
        </el-tag>
      </template>
      <template #operation="{ row }">
        <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </AdminTable>

    <el-dialog v-model="sendVisible" title="发送系统消息" width="540px" :close-on-click-modal="false">
      <el-form :model="sendForm" label-width="90px">
        <el-form-item label="发送对象">
          <el-radio-group v-model="sendForm.sendToAll">
            <el-radio :value="false">指定用户</el-radio>
            <el-radio :value="true">全体正常用户</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="!sendForm.sendToAll" label="用户 ID" required>
          <el-input v-model="sendForm.userIdsText" placeholder="多个用户 ID 用逗号分隔，如 2,3,4" />
        </el-form-item>
        <el-form-item label="消息类型" required>
          <el-select v-model="sendForm.msgType" style="width: 100%">
            <el-option label="订单通知" :value="1" />
            <el-option label="支付通知" :value="2" />
            <el-option label="退票通知" :value="3" />
            <el-option label="系统消息" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="消息标题" required>
          <el-input v-model="sendForm.title" maxlength="150" show-word-limit placeholder="请输入标题" />
        </el-form-item>
        <el-form-item label="消息内容" required>
          <el-input v-model="sendForm.content" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请输入消息内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="sendVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitSend">确认发送</el-button>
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
import { getAdminMessageStats, getAdminMessages, sendAdminMessage, deleteAdminMessage } from '@/api/admin'

const loading = ref(false)
const tableLoading = ref(false)
const submitting = ref(false)
const stats = reactive({ total: 0, unread: 0, read: 0 })
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const query = reactive({ keyword: '', msgType: null, isRead: null })
const sendVisible = ref(false)
const sendForm = reactive({ sendToAll: false, userIdsText: '', msgType: 4, title: '', content: '' })

const columns = [
  { prop: 'id', label: 'ID', width: 85 },
  { prop: 'username', label: '接收用户', width: 140, formatter: (v, row) => row.nickname ? `${row.nickname}（${v || '-'}）` : (v || '-') },
  { prop: 'msgType', label: '类型', width: 110 },
  { prop: 'title', label: '标题', minWidth: 190 },
  { prop: 'content', label: '内容', minWidth: 240 },
  { prop: 'bizNo', label: '关联业务号', width: 185 },
  { prop: 'isRead', label: '状态', width: 90 },
  { prop: 'createTime', label: '发送时间', width: 165, formatter: v => (v ? String(v).replace('T', ' ').slice(0, 19) : '-') }
]

function typeLabel(v) {
  return { 1: '订单通知', 2: '支付通知', 3: '退票通知', 4: '系统消息' }[v] || '-'
}

async function loadStats() {
  Object.assign(stats, await getAdminMessageStats())
}
async function loadMessages() {
  tableLoading.value = true
  try {
    const res = await getAdminMessages({ ...query, pageNum: pageNum.value, pageSize: pageSize.value })
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    tableLoading.value = false
  }
}
async function loadAll() {
  loading.value = true
  try { await Promise.all([loadStats(), loadMessages()]) } finally { loading.value = false }
}
function handleSearch() { pageNum.value = 1; loadMessages() }
function handleReset() { query.keyword = ''; query.msgType = null; query.isRead = null; handleSearch() }

async function submitSend() {
  const payload = {
    sendToAll: sendForm.sendToAll,
    msgType: sendForm.msgType,
    title: sendForm.title,
    content: sendForm.content
  }
  if (!sendForm.sendToAll) {
    const ids = sendForm.userIdsText.split(/[,，\s]+/).map(s => Number(s.trim())).filter(Boolean)
    if (!ids.length) { ElMessage.warning('请填写至少一个用户 ID'); return }
    payload.userIds = ids
  }
  submitting.value = true
  try {
    const res = await sendAdminMessage(payload)
    ElMessage.success(`已向 ${res.sentCount} 位用户发送消息`)
    sendVisible.value = false
    sendForm.title = ''
    sendForm.content = ''
    await loadAll()
  } finally { submitting.value = false }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除消息「${row.title}」？`, '确认删除', { type: 'warning' })
  await deleteAdminMessage(row.id)
  ElMessage.success('消息已删除')
  await loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.message-stat-grid { margin-bottom: 16px; }
</style>
