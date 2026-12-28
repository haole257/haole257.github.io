<template>
  <div class="card-panel">
    <div class="toolbar">
      <h3>退票审核</h3>
      <el-select v-model="refundStatus" placeholder="全部状态" clearable style="width: 150px" @change="loadRefunds">
        <el-option label="待审核" :value="0" />
        <el-option label="已通过" :value="1" />
        <el-option label="已拒绝" :value="2" />
      </el-select>
    </div>

    <el-table v-loading="loading" :data="refunds" border stripe>
      <el-table-column prop="refundNo" label="退款单号" width="180" />
      <el-table-column prop="orderNo" label="订单号" width="180" />
      <el-table-column prop="userId" label="用户ID" width="90" />
      <el-table-column prop="amount" label="退款金额(¥)" width="120" />
      <el-table-column prop="refundReason" label="退票原因" min-width="160" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.refundStatus === 0 ? 'warning' : row.refundStatus === 1 ? 'success' : 'info'">
            {{ statusText(row.refundStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="申请时间" width="170" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <template v-if="row.refundStatus === 0">
            <el-button link type="success" @click="handleAudit(row, true)">通过</el-button>
            <el-button link type="danger" @click="handleAudit(row, false)">拒绝</el-button>
          </template>
          <span v-else class="muted">已审核</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20]"
        layout="total, sizes, prev, pager, next"
        @size-change="loadRefunds"
        @current-change="loadRefunds"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminRefunds, auditRefund } from '@/api/admin'

const loading = ref(false)
const refunds = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const refundStatus = ref(null)

function statusText(s) {
  return { 0: '待审核', 1: '已通过', 2: '已拒绝', 3: '退款失败' }[s] || '未知'
}

async function loadRefunds() {
  loading.value = true
  try {
    const data = await getAdminRefunds({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      refundStatus: refundStatus.value
    })
    refunds.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    loading.value = false
  }
}

async function handleAudit(row, approve) {
  try {
    await ElMessageBox.confirm(approve ? '确认通过退票并退款吗？' : '确认拒绝该退票申请吗？', '审核确认', {
      type: approve ? 'warning' : 'info'
    })
    await auditRefund(row.id, approve)
    ElMessage.success(approve ? '退票审核通过，退款已完成' : '已拒绝退票申请')
    await loadRefunds()
  } catch (e) {}
}

onMounted(loadRefunds)
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
h3 { margin: 0; font-size: 17px; }
.muted { color: var(--text-muted); font-size: 12px; }
.pagination-wrap { display: flex; justify-content: center; margin-top: 20px; }
</style>
