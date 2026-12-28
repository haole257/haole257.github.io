<template>
  <div class="card-panel">
    <div class="toolbar">
      <h3>订单管理</h3>
      <el-select v-model="orderStatus" placeholder="全部状态" clearable style="width: 150px" @change="loadOrders">
        <el-option label="待支付" :value="1" />
        <el-option label="已支付" :value="2" />
        <el-option label="已取消" :value="3" />
        <el-option label="已退票" :value="4" />
        <el-option label="已完成" :value="5" />
      </el-select>
    </div>

    <el-table v-loading="loading" :data="orders" border stripe>
      <el-table-column prop="orderNo" label="订单号" width="180" />
      <el-table-column prop="userId" label="用户ID" width="90" />
      <el-table-column prop="movieName" label="电影" min-width="130" />
      <el-table-column prop="cinemaName" label="影院" min-width="150" />
      <el-table-column label="座位" min-width="120">
        <template #default="{ row }">{{ (row.items || []).map(i => i.seatCode).join('、') }}</template>
      </el-table-column>
      <el-table-column prop="payAmount" label="支付金额(¥)" width="120" />
      <el-table-column prop="refundAmount" label="退款金额(¥)" width="120" />
      <el-table-column label="订单状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.orderStatus === 1 ? 'warning' : row.orderStatus === 2 ? 'success' : 'info'">
            {{ statusText(row.orderStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="下单时间" width="170" />
    </el-table>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20]"
        layout="total, sizes, prev, pager, next"
        @size-change="loadOrders"
        @current-change="loadOrders"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAdminOrders } from '@/api/admin'

const loading = ref(false)
const orders = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const orderStatus = ref(null)

function statusText(s) {
  return { 1: '待支付', 2: '已支付', 3: '已取消', 4: '已退票', 5: '已完成' }[s] || '未知'
}

async function loadOrders() {
  loading.value = true
  try {
    const data = await getAdminOrders({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      orderStatus: orderStatus.value
    })
    orders.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    loading.value = false
  }
}

onMounted(loadOrders)
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
h3 { margin: 0; font-size: 17px; }
.pagination-wrap { display: flex; justify-content: center; margin-top: 20px; }
</style>
