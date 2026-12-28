<template>
  <div class="page-container">
    <EmptyState type="error" title="404 · 页面不存在" description="你访问的页面可能已移除或地址有误，返回首页继续浏览电影吧"
      retry-text="返回首页" @retry="router.push('/')" />
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import EmptyState from '@/components/EmptyState.vue'

const router = useRouter()
</script>
