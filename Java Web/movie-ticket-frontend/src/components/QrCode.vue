<template>
  <img :src="dataUrl" :width="size" :height="size" :alt="alt" class="qrcode-img" />
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import QRCode from 'qrcode'

const props = defineProps({
  value: { type: String, required: true },
  size: { type: Number, default: 160 },
  alt: { type: String, default: '二维码' }
})

const dataUrl = ref('')

async function render() {
  if (!props.value) return
  try {
    dataUrl.value = await QRCode.toDataURL(props.value, {
      width: props.size,
      margin: 1,
      errorCorrectionLevel: 'M'
    })
  } catch (e) {
    dataUrl.value = ''
  }
}

watch(() => props.value, render)
onMounted(render)
</script>

<style scoped>
.qrcode-img {
  display: block;
  border: 1px solid var(--border-light);
  border-radius: 6px;
  background: var(--bg-card-light);
}
</style>
