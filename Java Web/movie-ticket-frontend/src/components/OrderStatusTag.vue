<template>
  <el-tag :type="orderStatusType(status)" effect="dark" size="small" round disable-transitions>
    {{ orderStatusText(status) }}
  </el-tag>
</template>

<script setup>
import { orderStatusText, orderStatusType } from '@/utils/format'

defineProps({
  status: { type: [Number, String], default: 0 }
})
</script>
