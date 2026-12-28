<template>
  <article
    class="coupon-card"
    :class="[`is-${mode}`, { 'is-disabled': isDisabled, 'is-selected': selected }]"
    @click="handleCardClick"
  >
    <!-- 左侧券面值 -->
    <div class="cc-value">
      <template v-if="coupon.couponType === 2">
        <span class="cc-num ui-tabular">{{ rateText }}<i>折</i></span>
        <span class="cc-cond">{{ coupon.maxDiscount ? `最高减${amount(coupon.maxDiscount)}` : '折扣券' }}</span>
      </template>
      <template v-else>
        <span class="cc-num ui-tabular"><i>¥</i>{{ faceText }}</span>
        <span class="cc-cond">{{ condText }}</span>
      </template>
      <span v-if="coupon.couponType === 4" class="cc-flag">限时</span>
      <span v-if="coupon.couponType === 1" class="cc-flag">满减</span>
      <span v-if="coupon.couponType === 3" class="cc-flag">代金</span>
    </div>

    <!-- 右侧信息与操作 -->
    <div class="cc-body">
      <h4 class="cc-name ui-ellipsis-1" :title="coupon.name">{{ coupon.name || '优惠券' }}</h4>
      <p class="cc-meta ui-ellipsis-1">{{ scopeLabel }} · {{ validText }}</p>
      <p v-if="coupon.description" class="cc-desc ui-ellipsis-2">{{ coupon.description }}</p>

      <div class="cc-foot">
        <span class="cc-state ui-ellipsis-1" :title="stateText">{{ stateText }}</span>

        <el-button
          v-if="mode === 'center'"
          size="small"
          :type="canClaim ? 'danger' : 'info'"
          :plain="!canClaim"
          :disabled="!canClaim || loading"
          :loading="loading"
          @click.stop="emit('claim', coupon)"
        >
          {{ canClaim ? '立即领取' : (coupon.claimHint || '不可领取') }}
        </el-button>

        <el-button
          v-else-if="mode === 'wallet'"
          size="small"
          :type="coupon.status === 0 ? 'danger' : 'info'"
          :plain="coupon.status !== 0"
          :disabled="coupon.status !== 0"
          @click.stop="emit('use', coupon)"
        >
          {{ coupon.status === 0 ? '去使用' : statusShortText }}
        </el-button>

        <el-button
          v-else
          size="small"
          :type="selected ? 'danger' : ''"
          :plain="!selected"
          :disabled="!available"
          @click.stop="emit('select', coupon)"
        >
          {{ selected ? '已选用' : (available ? '选用' : '不可用') }}
        </el-button>
      </div>
    </div>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import { amount, date } from '@/utils/format'

const props = defineProps({
  /** 券对象：CouponVO（领券中心）或 UserCouponVO（券包 / 下单选用） */
  coupon: { type: Object, required: true },
  /** center-领券中心，wallet-我的券包，select-下单选用 */
  mode: { type: String, default: 'center' },
  loading: { type: Boolean, default: false },
  selected: { type: Boolean, default: false },
  /** 仅 select 模式生效 */
  available: { type: Boolean, default: true },
  unavailableReason: { type: String, default: '' },
  discount: { type: [Number, String], default: 0 },
  payAmount: { type: [Number, String], default: 0 }
})

const emit = defineEmits(['claim', 'select', 'use'])

const SCOPE_LABEL = { 1: '全场通用', 2: '指定影片', 3: '指定影院', 4: '指定场次' }
const STATUS_SHORT = { 1: '已使用', 2: '已过期', 3: '已作废' }

function fmt(value) {
  const n = Number(value ?? 0)
  if (!Number.isFinite(n)) return '0'
  return Number.isInteger(n) ? String(n) : n.toFixed(2)
}

const canClaim = computed(() => props.coupon.canClaim === true)

const isDisabled = computed(() => {
  if (props.mode === 'center') return !canClaim.value
  if (props.mode === 'select') return !props.available
  return props.coupon.status !== 0
})

const rateText = computed(() => fmt(props.coupon.discountRate))
const faceText = computed(() => fmt(props.coupon.faceValue))

const condText = computed(() => {
  const c = props.coupon
  if (c.couponType === 3) return '无门槛'
  const min = Number(c.minAmount || 0)
  return min > 0 ? `满${fmt(min)}元可用` : '无门槛'
})

const scopeLabel = computed(() => SCOPE_LABEL[props.coupon.scopeType] || '全场通用')

const validText = computed(() => {
  const c = props.coupon
  const end = c.expireTime || c.endTime
  return end ? `有效期至 ${date(end)}` : '长期有效'
})

const statusShortText = computed(() => STATUS_SHORT[props.coupon.status] || '不可用')

const stateText = computed(() => {
  const c = props.coupon
  if (props.mode === 'select') {
    if (!props.available) return props.unavailableReason || c.unavailableReason || '不适用于当前订单'
    return `可减 ${amount(props.discount)} · 券后 ${amount(props.payAmount)}`
  }
  if (props.mode === 'wallet') {
    if (c.status === 0) return c.expireTime ? `有效期至 ${date(c.expireTime)}` : '未使用'
    if (c.status === 1) return c.orderNo ? `已用于订单 ${c.orderNo}` : '已使用'
    if (c.status === 2) return c.expireTime ? `已于 ${date(c.expireTime)} 过期` : '已过期'
    return '已作废'
  }
  if (c.claimHint) return c.claimHint
  if (c.remainingCount != null) return `剩余 ${c.remainingCount} 张`
  return '不限量'
})

function handleCardClick() {
  if (props.mode === 'select' && props.available) {
    emit('select', props.coupon)
  }
}
</script>

<style scoped>
.coupon-card {
  display: flex;
  min-height: 112px;
  border-radius: var(--radius-md);
  border: 1px solid var(--ui-border);
  background: var(--ui-surface);
  overflow: hidden;
  transition: border-color 0.15s, box-shadow 0.15s, transform 0.15s;
}
.coupon-card.is-select { cursor: pointer; }
.coupon-card.is-select:not(.is-disabled):hover { transform: translateY(-2px); box-shadow: var(--shadow-hover); }
.coupon-card.is-selected { border-color: var(--ui-primary); box-shadow: 0 0 0 2px rgba(79, 70, 229, 0.35); }
.coupon-card.is-disabled { opacity: 0.62; }

.cc-value {
  position: relative;
  flex: 0 0 118px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 12px 8px;
  color: #FFFFFF;
  background: var(--brand-gradient);
  border-right: 1px dashed rgba(255, 255, 255, 0.35);
}
.coupon-card.is-disabled .cc-value {
  background: linear-gradient(150deg, #475569 0%, #334155 70%);
}
.cc-num { font-size: 30px; font-weight: 800; line-height: 1; letter-spacing: -0.5px; }
.cc-num i { font-size: 14px; font-style: normal; font-weight: 700; margin: 0 1px; }
.cc-cond { font-size: 11px; opacity: 0.92; text-align: center; }
.cc-flag {
  position: absolute;
  top: 6px;
  left: 6px;
  padding: 0 5px;
  font-size: 10px;
  line-height: 16px;
  border-radius: 4px;
  background: var(--bg-overlay);
  color: #FFFFFF;
}

.cc-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
}
.cc-name { margin: 0; font-size: var(--font-base); font-weight: 700; color: var(--ui-text); }
.cc-meta { margin: 0; font-size: 11px; color: var(--ui-muted); }
.cc-desc { margin: 0; font-size: 11px; color: var(--ui-dim); line-height: 1.5; }
.cc-foot {
  margin-top: auto;
  padding-top: 6px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
}
.cc-state { font-size: 11px; color: var(--ui-muted); flex: 1; min-width: 0; }

@media (max-width: 576px) {
  .cc-value { flex-basis: 96px; }
  .cc-num { font-size: 24px; }
}
</style>
