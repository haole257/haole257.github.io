<template>
  <el-dialog v-model="visible" class="qr-pay-dialog" width="min(460px, 92vw)"
    title="支付宝扫码支付" align-center :close-on-click-modal="false" @closed="onClosed">
    <div v-if="payload" class="qr-body">
      <div class="qr-order-row">
        <span class="qr-label">订单号</span>
        <b class="qr-order-no">{{ payload.orderNo }}</b>
      </div>

      <div class="qr-amount-row">
        <span class="qr-label">应付金额</span>
        <b class="qr-amount">¥ {{ payload.amount }}</b>
      </div>

      <div class="qr-frame">
        <QrCode v-if="payload.qrCode" :value="payload.qrCode" :size="220" alt="支付宝扫码支付二维码" />
        <div v-else class="qr-empty">二维码生成失败，请关闭后重新发起支付</div>
      </div>

      <p class="qr-hint">请使用支付宝沙箱 App 扫码支付，支付成功后会自动确认</p>

      <div v-if="payload.buyerAccount || payload.buyerPasswordTip" class="qr-buyer">
        <span v-if="payload.buyerAccount">沙箱买家账号：{{ payload.buyerAccount }}</span>
        <span v-if="payload.buyerPasswordTip">支付密码：{{ payload.buyerPasswordTip }}</span>
      </div>

      <div class="qr-status" :class="'is-' + statusLevel">
        <span class="qr-status-dot" />
        <span class="qr-status-text">{{ statusText }}</span>
        <span v-if="lastSyncAt" class="qr-status-time">最近同步 {{ lastSyncAt }}</span>
      </div>

      <p class="qr-expire">二维码 10 分钟内有效，超时请关闭后重新发起支付；{{ isLocal ? '本地模拟模式请点击下方按钮确认付款' : `每 ${POLL_INTERVAL} 秒自动刷新状态` }}</p>
    </div>

    <template #footer>
      <el-button class="qr-btn-secondary" @click="visible = false">关闭</el-button>
      <el-button class="qr-btn-primary" :loading="syncing" @click="handleConfirm">
        我已完成支付，刷新状态
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import QrCode from '@/components/QrCode.vue'
import { queryAlipayPay, mockCashierPay } from '@/api/alipay'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  /** createAlipayPay 返回的 AlipayPayVO */
  payload: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue', 'paid'])

const POLL_INTERVAL = 5
const visible = computed({
  get: () => props.modelValue,
  set: v => emit('update:modelValue', v)
})
const isLocal = computed(() => props.payload?.qrMode === 'LOCAL_QR')
const syncing = ref(false)
const statusText = ref('等待扫码付款')
const statusLevel = ref('info')
const lastSyncAt = ref('')
const seconds = ref(POLL_INTERVAL)
let timer = null
let inFlight = false
let lastStatusKey = ''

/** 打开时启动 5 秒静默轮询；本地模拟模式无需轮询，由按钮触发出票 */
function startPolling() {
  stopPolling()
  if (isLocal.value) return
  seconds.value = POLL_INTERVAL
  timer = setInterval(() => {
    seconds.value -= 1
    if (seconds.value > 0) return
    seconds.value = POLL_INTERVAL
    checkStatus(false)
  }, 1000)
}

function stopPolling() {
  if (timer) clearInterval(timer)
  timer = null
}

function onClosed() {
  stopPolling()
  inFlight = false
  lastStatusKey = ''
  statusText.value = '等待扫码付款'
  statusLevel.value = 'info'
  lastSyncAt.value = ''
  seconds.value = POLL_INTERVAL
}

watch(() => props.modelValue, v => {
  if (v) startPolling()
  else stopPolling()
})

/** 静默查询交易状态；成功时后端已补偿出票，通知父组件刷新详情并关闭弹窗 */
async function checkStatus(notify = false) {
  if (inFlight || !props.payload?.orderNo) return null
  inFlight = true
  try {
    const r = await queryAlipayPay(props.payload.orderNo)
    const ok = r.compensated || r.tradeStatus === 'TRADE_SUCCESS' || r.tradeStatus === 'TRADE_FINISHED'
    statusText.value = r.statusText || r.tradeStatus || '等待扫码付款'
    statusLevel.value = ok ? 'success' : (r.gatewayError ? 'warning' : 'info')
    lastSyncAt.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
    const key = [r.tradeStatus, r.statusText, r.gatewayError, r.compensated].join('|')
    const changed = key !== lastStatusKey
    lastStatusKey = key
    if (ok) {
      if (notify || changed) ElMessage.success('支付结果已同步，电子票已生成')
      emit('paid')
      visible.value = false
    } else if (notify && r.gatewayError) {
      ElMessage.warning(`支付状态查询失败：${statusText.value}`)
    } else if (notify) {
      ElMessage.info(`支付状态：${statusText.value}`)
    }
    return r
  } catch (e) {
    if (notify) ElMessage.error('支付状态查询失败')
  } finally {
    inFlight = false
  }
}

/** 本地模拟：直接调 mock-cashier/pay 幂等出票；真实沙箱：主动查询一次并提示 */
async function handleConfirm() {
  if (syncing.value) return
  syncing.value = true
  try {
    if (isLocal.value) {
      await mockCashierPay(props.payload.orderNo)
      ElMessage.success('支付成功，电子票已生成')
      emit('paid')
      visible.value = false
    } else {
      await checkStatus(true)
    }
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    syncing.value = false
  }
}

onBeforeUnmount(stopPolling)
</script>

<style scoped>
.qr-body { display: flex; flex-direction: column; align-items: center; }
.qr-order-row { width: 100%; display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.qr-label { font-size: 13px; color: #8FA0B8; }
.qr-order-no { font-size: 13px; font-weight: 600; color: #C7D2E1; word-break: break-all; text-align: right; }
.qr-amount-row { width: 100%; display: flex; justify-content: space-between; align-items: baseline; gap: 12px; margin: 10px 0 18px; }
.qr-amount { font-size: 28px; font-weight: 800; color: #FBBF24; font-variant-numeric: tabular-nums; }
.qr-frame {
  display: flex; align-items: center; justify-content: center;
  width: 244px; min-height: 244px; padding: 12px;
  background: #FFFFFF; border: 1px solid #26324A; border-radius: 12px;
}
.qr-frame :deep(.qrcode-img) { background: #FFFFFF; border: none; border-radius: 0; }
.qr-empty { color: #94A3B8; font-size: 13px; text-align: center; line-height: 1.7; }
.qr-hint { margin: 16px 0 0; font-size: 13px; color: #C7D2E1; text-align: center; line-height: 1.7; }
.qr-buyer {
  width: 100%; margin-top: 14px; padding: 10px 14px;
  display: flex; flex-direction: column; gap: 4px;
  background: #101827; border: 1px solid #26324A; border-radius: 10px;
  font-size: 12px; color: #8FA0B8;
}
.qr-status {
  width: 100%; margin-top: 14px; padding: 9px 14px;
  display: flex; align-items: center; gap: 8px;
  background: #101827; border: 1px solid #26324A; border-radius: 10px;
}
.qr-status-dot { width: 7px; height: 7px; border-radius: 50%; flex: 0 0 7px; background: #38BDF8; }
.qr-status.is-success .qr-status-dot { background: #22C55E; }
.qr-status.is-warning .qr-status-dot { background: #FBBF24; }
.qr-status.is-error .qr-status-dot { background: #F87171; }
.qr-status-text { flex: 1; min-width: 0; font-size: 12px; color: #C7D2E1; }
.qr-status.is-success .qr-status-text { color: #22C55E; }
.qr-status.is-error .qr-status-text { color: #F87171; }
.qr-status-time { font-size: 11px; color: #8FA0B8; white-space: nowrap; }
.qr-expire { margin: 12px 0 0; font-size: 11px; color: #8FA0B8; line-height: 1.7; text-align: center; }
</style>

<style>
/* el-dialog 通过 teleport 渲染到 body，需用非 scoped 规则覆盖 Element Plus 浅色变量 */
.qr-pay-dialog {
  --el-dialog-bg-color: #141D2F;
  --el-dialog-border-radius: 16px;
  --el-text-color-primary: #F8FAFC;
  --el-text-color-regular: #C7D2E1;
  --el-border-color: #26324A;
  --el-color-primary: #6366F1;
  background: #141D2F;
  border: 1px solid #26324A;
  border-radius: 16px;
  box-shadow: 0 24px 64px rgba(2, 6, 23, .6);
}
.qr-pay-dialog .el-dialog__header { margin-right: 0; padding: 18px 22px; border-bottom: 1px solid #26324A; }
.qr-pay-dialog .el-dialog__title { color: #F8FAFC; font-size: 17px; font-weight: 700; }
.qr-pay-dialog .el-dialog__headerbtn { top: 14px; right: 14px; }
.qr-pay-dialog .el-dialog__headerbtn .el-dialog__close { color: #8FA0B8; }
.qr-pay-dialog .el-dialog__headerbtn:hover .el-dialog__close { color: #F8FAFC; }
.qr-pay-dialog .el-dialog__body { padding: 20px 22px; }
.qr-pay-dialog .el-dialog__footer { padding: 16px 22px; border-top: 1px solid #26324A; }
.qr-pay-dialog .qr-btn-primary,
.qr-pay-dialog .qr-btn-secondary {
  --el-button-bg-color: #6366F1;
  --el-button-border-color: #6366F1;
  --el-button-text-color: #F8FAFC;
  --el-button-hover-bg-color: #4F46E5;
  --el-button-hover-border-color: #4F46E5;
  --el-button-hover-text-color: #F8FAFC;
  --el-button-active-bg-color: #4F46E5;
  --el-button-active-border-color: #4F46E5;
  border-radius: 10px;
  font-weight: 600;
}
.qr-pay-dialog .qr-btn-primary:hover,
.qr-pay-dialog .qr-btn-primary:focus { background: #4F46E5; border-color: #4F46E5; color: #F8FAFC; }
.qr-pay-dialog .qr-btn-secondary {
  --el-button-bg-color: transparent;
  --el-button-border-color: #35445F;
  --el-button-text-color: #C7D2E1;
  --el-button-hover-bg-color: #232A4D;
  --el-button-hover-border-color: #7C8CFF;
  --el-button-hover-text-color: #F8FAFC;
  background: transparent; border-color: #35445F; color: #C7D2E1;
}
.qr-pay-dialog .qr-btn-secondary:hover,
.qr-pay-dialog .qr-btn-secondary:focus { background: #232A4D; border-color: #7C8CFF; color: #F8FAFC; }
.qr-pay-dialog .qr-btn-primary:focus-visible,
.qr-pay-dialog .qr-btn-secondary:focus-visible { outline: 2px solid #7C8CFF; outline-offset: 2px; }
</style>
