<template>
  <article class="ticket-card" :class="{ 'is-invalid': ticket.ticketStatus !== 1 }">
    <div class="tc-stub">
      <div class="tc-label">电子票 · ADMIT ONE</div>
      <div class="tc-movie ui-ellipsis-2">{{ movieName || '电影票' }}</div>
      <div class="tc-row"><span>影院影厅</span><b class="ui-ellipsis-1">{{ cinemaName || '-' }}{{ hallName ? ` · ${hallName}` : '' }}</b></div>
      <div class="tc-row"><span>开场时间</span><b>{{ dateTime(startTime) }}</b></div>
      <div class="tc-row"><span>座位</span><b class="tc-seat">{{ ticket.seatCode || '-' }}</b></div>
      <div v-if="ticketPrice != null" class="tc-row"><span>票面价</span><b>{{ amount(ticketPrice) }}</b></div>
      <div class="tc-divider" />
      <div class="tc-code">
        <span class="tc-code-label">核销码</span>
        <code class="tc-code-value ui-tabular">{{ ticket.ticketNo || '-' }}</code>
      </div>
      <el-tag class="tc-status" size="small" round :type="statusType" effect="dark">{{ statusText }}</el-tag>
    </div>

    <div class="tc-qr">
      <QrCode :value="ticket.qrCode || ticket.ticketNo || 'MOVIETICKET'" :size="132" alt="电子票二维码" />
      <p class="tc-qr-tip">出示二维码检票</p>
    </div>

    <div class="tc-notch tc-notch--top" />
    <div class="tc-notch tc-notch--bottom" />
  </article>
</template>

<script setup>
import { computed } from 'vue'
import QrCode from '@/components/QrCode.vue'
import { amount, dateTime } from '@/utils/format'

const props = defineProps({
  ticket: { type: Object, required: true },
  movieName: { type: String, default: '' },
  cinemaName: { type: String, default: '' },
  hallName: { type: String, default: '' },
  startTime: { type: [String, Date], default: '' },
  /** 票面价：Ticket 实体无此字段，由 OrderItem 按座位匹配后传入 */
  ticketPrice: { type: [Number, String], default: null }
})

const STATUS = {
  0: { text: '待出票', type: 'info' },
  1: { text: '有效', type: 'success' },
  2: { text: '已检票', type: 'primary' },
  3: { text: '已退票', type: 'danger' },
  4: { text: '已过期', type: 'info' }
}
const statusText = computed(() => STATUS[props.ticket.ticketStatus]?.text || '未知')
const statusType = computed(() => STATUS[props.ticket.ticketStatus]?.type || 'info')
</script>

<style scoped>
.ticket-card {
  position: relative;
  display: flex;
  align-items: stretch;
  gap: var(--space-4);
  width: 100%;
  max-width: 520px;
  padding: 18px 20px;
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-md);
  background:
    radial-gradient(circle at 0% 0%, rgba(79, 70, 229, 0.12), transparent 45%),
    var(--ui-surface-2);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}
.ticket-card.is-invalid { filter: grayscale(0.6); opacity: 0.82; }
.tc-stub { flex: 1; min-width: 0; position: relative; }
.tc-label { font-size: 10px; letter-spacing: 2px; color: var(--ui-primary); font-weight: 700; }
.tc-movie { margin: 6px 0 12px; font-size: var(--font-md); font-weight: 700; color: var(--ui-text); line-height: 1.4; }
.tc-row { display: flex; justify-content: space-between; gap: 12px; font-size: var(--font-xs); padding: 3px 0; }
.tc-row span { color: var(--ui-dim); flex: 0 0 auto; }
.tc-row b { color: var(--ui-muted); font-weight: 600; text-align: right; min-width: 0; }
.tc-seat { color: var(--ui-accent) !important; font-size: var(--font-sm); }
.tc-divider { margin: 12px 0 8px; border-top: 1px dashed var(--ui-border); }
.tc-code { display: flex; align-items: baseline; gap: 8px; }
.tc-code-label { font-size: var(--font-xs); color: var(--ui-dim); flex: 0 0 auto; }
.tc-code-value { font-size: var(--font-sm); color: var(--ui-text); letter-spacing: 1px; word-break: break-all; }
.tc-status { position: absolute; right: 0; top: 0; }
.tc-qr {
  flex: 0 0 auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding-left: var(--space-4);
  border-left: 1px dashed var(--ui-border);
}
.tc-qr-tip { margin: 0; font-size: 11px; color: var(--ui-dim); }
.tc-notch {
  position: absolute;
  left: calc(100% - 176px);
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: var(--ui-bg);
}
.tc-notch--top { top: -7px; }
.tc-notch--bottom { bottom: -7px; }

@media (max-width: 576px) {
  .ticket-card { padding: 14px; gap: var(--space-3); }
  .tc-status { position: static; margin-top: 6px; }
}
</style>
