<template>
  <div class="admin-page-header">
    <div>
      <h2 class="admin-page-title">{{ title }}</h2>
      <div v-if="description || $slots.description" class="admin-page-desc">
        <slot name="description">{{ description }}</slot>
      </div>
    </div>
    <div v-if="$slots.actions" class="admin-page-actions">
      <slot name="actions" />
    </div>
  </div>
</template>

<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' }
})
</script>
