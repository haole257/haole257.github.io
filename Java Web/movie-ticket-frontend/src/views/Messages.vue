<template>
  <div class="page-container messages-page">
    <PageHeader title="消息中心" description="订单、支付、退票与系统通知集中查阅">
      <el-button class="ui-btn-md" :disabled="!unreadCount" @click="handleMarkAll">全部标为已读</el-button>
    </PageHeader>

    <div class="ui-surface message-panel">
      <div class="message-toolbar">
        <el-tabs v-model="activeTab" @tab-change="handleTabChange">
          <el-tab-pane label="全部消息" name="all" />
          <el-tab-pane :label="unreadCount ? `未读（${unreadCount}）` : '未读'" name="unread" />
          <el-tab-pane label="订单通知" name="1" />
          <el-tab-pane label="支付通知" name="2" />
          <el-tab-pane label="退票通知" name="3" />
          <el-tab-pane label="系统消息" name="4" />
        </el-tabs>
      </div>

      <div v-loading="loading" class="message-list">
        <div
          v-for="m in list"
          :key="m.id"
          class="message-item"
          :class="{ 'is-unread': m.isRead === 0 }"
          @click="handleOpen(m)"
        >
          <div class="mi-icon"><el-icon :size="20"><component :is="iconFor(m.msgType)" /></el-icon></div>
          <div class="mi-body">
            <div class="mi-head">
              <b>{{ m.title }}</b>
              <el-tag size="small" effect="plain" :type="m.msgType === 3 ? 'warning' : m.msgType === 2 ? 'success' : 'primary'">
                {{ typeLabel(m.msgType) }}
              </el-tag>
              <span class="mi-time">{{ fmtTime(m.createTime) }}</span>
              <span v-if="m.isRead === 0" class="mi-dot" />
            </div>
            <p>{{ m.content }}</p>
            <span v-if="m.bizNo" class="mi-biz">关联业务：{{ m.bizNo }}</span>
          </div>
          <el-button v-if="m.isRead === 0" link type="primary" class="mi-read" @click.stop="handleRead(m)">标为已读</el-button>
        </div>
        <EmptyState v-if="!loading && !list.length" type="empty" title="暂无消息" description="新的订单与系统通知会显示在这里" />
      </div>

      <div v-if="total > pageSize" class="message-pagination">
        <el-pagination
          :current-page="pageNum"
          :page-size="pageSize"
          :total="total"
          layout="prev, pager, next"
          background
          @current-change="v => { pageNum = v; loadMessages() }"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '@/store/app'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import { getMyMessages, getMyUnreadCount, markMessageRead, markAllMessagesRead } from '@/api/message'

const router = useRouter()
const appStore = useAppStore()
const activeTab = ref('all')
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const unreadCount = ref(0)

function typeLabel(v) {
  return { 1: '订单通知', 2: '支付通知', 3: '退票通知', 4: '系统消息' }[v] || '系统消息'
}
function iconFor(v) {
  return { 1: 'Tickets', 2: 'Wallet', 3: 'RefreshLeft', 4: 'Bell' }[v] || 'Bell'
}
function fmtTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : '-'
}

async function loadUnread() {
  try {
    const res = await getMyUnreadCount()
    unreadCount.value = res.unreadCount || 0
    appStore.setUnreadCount?.(unreadCount.value)
  } catch (e) { /* 忽略未读计数错误 */ }
}

async function loadMessages() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (activeTab.value === 'unread') params.isRead = 0
    else if (activeTab.value !== 'all') params.msgType = Number(activeTab.value)
    const res = await getMyMessages(params)
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function handleTabChange() {
  pageNum.value = 1
  loadMessages()
}

async function handleRead(m) {
  await markMessageRead(m.id)
  m.isRead = 1
  await loadUnread()
}

function handleOpen(m) {
  if (m.isRead === 0) handleRead(m)
  if (m.bizNo && m.bizNo.startsWith('MT')) router.push(`/orders/${m.bizNo}`)
}

async function handleMarkAll() {
  await markAllMessagesRead()
  ElMessage.success('已全部标为已读')
  await Promise.all([loadMessages(), loadUnread()])
}

onMounted(async () => {
  await Promise.all([loadMessages(), loadUnread()])
})
</script>

<style scoped>
.messages-page { padding-bottom: 40px; }
.message-panel { padding: 6px 20px 18px; }
.message-toolbar :deep(.el-tabs__header) { margin-bottom: 4px; }
.message-list { min-height: 240px; }
.message-item {
  position: relative; display: flex; align-items: flex-start; gap: 14px;
  padding: 16px 12px; border-bottom: 1px solid var(--ui-border, #26324A);
  cursor: pointer; transition: background .15s ease;
}
.message-item:hover { background: var(--ui-surface-hover, rgba(99, 102, 241, .08)); }
.message-item.is-unread { background: var(--ui-primary-soft, rgba(99, 102, 241, .10)); }
.mi-icon {
  width: 38px; height: 38px; flex: 0 0 38px; border-radius: 10px;
  display: flex; align-items: center; justify-content: center;
  background: var(--ui-primary-soft, #232A4D); color: var(--color-primary, #818CF8);
}
.mi-body { flex: 1; min-width: 0; }
.mi-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.mi-head b { font-size: 15px; color: var(--text-primary, #F8FAFC); }
.mi-time { margin-left: auto; font-size: 12px; color: var(--text-muted-light, #8FA0B8); }
.mi-dot { width: 8px; height: 8px; border-radius: 50%; background: #6366F1; }
.mi-body p { margin: 6px 0 0; font-size: 13px; color: var(--text-secondary, #C7D2E1); line-height: 1.6; }
.mi-biz { display: inline-block; margin-top: 6px; font-size: 12px; color: var(--text-muted-light, #8FA0B8); }
.mi-read { flex: 0 0 auto; font-size: 12px; }
.message-pagination { display: flex; justify-content: center; margin-top: 18px; }
</style>
