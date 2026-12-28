<template>
  <div class="cashier">
    <div class="cashier-header">
      <div class="brand">支付宝 · 沙箱收银台</div>
      <div class="sub">Alipay Sandbox Cashier（本地模拟）</div>
    </div>

    <div class="cashier-body">
      <el-result icon="info" title="确认付款" sub-title="本页面用于无密钥环境下演示完整支付链路">
        <template #extra>
          <div class="order-box">
            <div class="row"><span>商户</span><b>烧冻鸡翅观影 · 电影票在线购票系统</b></div>
            <div class="row"><span>商品</span><b>{{ subject }}</b></div>
            <div class="row"><span>订单号</span><b>{{ orderNo }}</b></div>
            <div class="row amount"><span>付款金额</span><b>¥ {{ amount }}</b></div>
          </div>

          <el-alert type="warning" :closable="false" show-icon class="tip"
            title="本地模拟模式"
            description="未配置支付宝沙箱 APPID/密钥，此处不会跳转 openapi-sandbox。点击「确认付款」将模拟异步通知并触发后端验签后的幂等出票；配置密钥后会自动切换为真实沙箱收银台。" />

          <div class="actions">
            <el-button type="primary" size="large" :loading="paying" @click="handlePay">
              确认付款 ¥{{ amount }}
            </el-button>
            <el-button size="large" @click="handleCancel">取消支付</el-button>
          </div>
          <p class="muted">付款成功后将跳转支付结果页，可直达电子票；沙箱买家账号与支付密码请在支付宝开放平台「沙箱账号」页面查看</p>
        </template>
      </el-result>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { mockCashierPay } from '@/api/alipay'

const route = useRoute()
const router = useRouter()
const orderNo = route.query.orderNo || ''
const amount = route.query.amount || '0.00'
const subject = route.query.subject || '烧冻鸡翅观影-电影票'
const paying = ref(false)

async function handlePay() {
  if (!orderNo) {
    ElMessage.error('缺少订单号')
    return
  }
  paying.value = true
  try {
    await mockCashierPay(orderNo)
    ElMessage.success('支付成功，电子票已生成')
    // 支付结果页：成功动画 + 电子票/继续购票/查看订单三入口（仅前端跳转，后端链路不变）
    router.replace({ path: '/pay/success', query: { orderNo, amount, subject } })
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    paying.value = false
  }
}

function handleCancel() {
  router.replace(orderNo ? `/orders/${orderNo}` : '/orders')
}
</script>

<style scoped>
.cashier { min-height: 100vh; background: var(--bg-page-light); }
.cashier-header {
  background: linear-gradient(90deg, #1677ff, #0e5fd8);
  color: #FFFFFF; padding: 22px 40px;
}
.brand { font-size: 20px; font-weight: 700; }
.sub { font-size: 12px; opacity: .85; margin-top: 4px; }
.cashier-body { max-width: 720px; margin: 32px auto; background: var(--bg-card-light); border-radius: 10px; padding: 24px; box-shadow: 0 4px 20px rgba(0,0,0,.06); }
.order-box { text-align: left; max-width: 520px; margin: 0 auto 18px; border: 1px solid var(--border-light); border-radius: 8px; padding: 14px 20px; }
.row { display: flex; justify-content: space-between; gap: 20px; padding: 7px 0; font-size: 14px; }
.row span { color: var(--text-secondary-light); }
.row b { font-weight: 600; word-break: break-all; text-align: right; }
.row.amount b { color: #B45309; font-size: 20px; }
.tip { max-width: 520px; margin: 0 auto 20px; text-align: left; }
.actions { display: flex; gap: 14px; justify-content: center; margin-top: 8px; }
.muted { color: var(--text-muted-light); font-size: 12px; margin-top: 18px; }
</style>
