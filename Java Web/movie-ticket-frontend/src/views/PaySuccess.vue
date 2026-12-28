<template>
  <div class="page-container pay-success">
    <section class="ui-surface success-card">
      <div class="check-wrap">
        <div class="check-ring" />
        <div class="check-circle"><el-icon :size="44"><Select /></el-icon></div>
      </div>

      <h1>支付成功</h1>
      <p class="sub">电子票已生成，开场前出示二维码即可检票</p>

      <div class="order-meta">
        <div class="meta-row"><span>订单号</span><b class="ui-tabular">{{ orderNo || '-' }}</b></div>
        <div class="meta-row"><span>支付金额</span><b class="ui-tabular">{{ orderAmount }}</b></div>
        <div class="meta-row"><span>商品</span><b>{{ subject }}</b></div>
      </div>

      <div class="actions">
        <el-button v-if="orderNo" type="primary" size="large" class="ui-btn-lg" @click="router.push(`/orders/${orderNo}`)">
          查看电子票
        </el-button>
        <el-button size="large" class="ui-btn-lg" @click="router.push('/orders')">我的订单</el-button>
        <el-button size="large" class="ui-btn-lg" @click="router.push('/')">继续购票</el-button>
      </div>

      <p class="hint">若页面未及时显示出票结果，可在订单详情点击「立即刷新状态」主动查询交易状态，系统会自动补偿出票。</p>
    </section>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { amount } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const orderNo = route.query.orderNo || ''
const subject = route.query.subject || '烧冻鸡翅观影-电影票'
const orderAmount = computed(() => amount(route.query.amount || 0))
</script>

<style scoped>
.pay-success { display: flex; justify-content: center; padding-top: var(--space-6); }
.success-card { width: 100%; max-width: 640px; padding: var(--space-6) var(--space-5); text-align: center; }
.check-wrap { position: relative; width: 96px; height: 96px; margin: 0 auto var(--space-4); }
.check-circle {
  position: relative; z-index: 1;
  width: 76px; height: 76px; margin: 10px auto;
  display: flex; align-items: center; justify-content: center;
  border-radius: 50%; color: #FFFFFF;
  background: linear-gradient(140deg, var(--color-success), #166534);
  box-shadow: 0 8px 28px rgba(34, 197, 94, 0.35);
  animation: pop 0.45s cubic-bezier(0.34, 1.56, 0.64, 1);
}
.check-ring {
  position: absolute; inset: 0; border-radius: 50%;
  border: 2px solid var(--ui-success); opacity: 0;
  animation: ripple 1.8s ease-out infinite;
}
h1 { margin: 0 0 6px; font-size: var(--font-2xl); color: var(--ui-text); }
.sub { margin: 0 0 var(--space-5); font-size: var(--font-sm); color: var(--ui-muted); }
.order-meta { max-width: 440px; margin: 0 auto var(--space-5); padding: var(--space-3) var(--space-4); border: 1px solid var(--ui-border); border-radius: var(--radius-md); background: var(--ui-surface-2); }
.meta-row { display: flex; justify-content: space-between; gap: var(--space-3); padding: 7px 0; font-size: var(--font-sm); }
.meta-row span { color: var(--ui-dim); flex: 0 0 auto; }
.meta-row b { color: var(--ui-text); font-weight: 600; text-align: right; word-break: break-all; }
.actions { display: flex; justify-content: center; gap: var(--space-3); flex-wrap: wrap; }
.hint { margin: var(--space-5) 0 0; font-size: var(--font-xs); color: var(--ui-dim); line-height: 1.8; }

@keyframes pop {
  from { transform: scale(0.4); opacity: 0; }
  to { transform: scale(1); opacity: 1; }
}
@keyframes ripple {
  0% { transform: scale(0.8); opacity: 0.6; }
  100% { transform: scale(1.5); opacity: 0; }
}
@media (prefers-reduced-motion: reduce) {
  .check-circle, .check-ring { animation: none; }
}
</style>
