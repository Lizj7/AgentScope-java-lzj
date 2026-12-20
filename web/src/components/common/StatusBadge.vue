<script setup>
defineProps({ status: { type: String, required: true } })
</script>

<template>
  <span class="status-badge" :class="status">{{ status }}</span>
</template>

<style lang="scss" scoped>
.status-badge { display: inline-flex; width: fit-content; padding: 5px 9px; color: #687a73; background: #edf3fb; border-radius: 20px; font-size: 10px; white-space: nowrap; }
.status-badge.succeeded, .status-badge.active, .status-badge.ok, .status-badge.published { color: #11a6a1; background: #e4f8f4; }
.status-badge.failed, .status-badge.error, .status-badge.disabled { color: #a74735; background: #f7e4df; }
.status-badge.running, .status-badge.waiting_async_job, .status-badge.pending, .status-badge.waiting_human { color: #8d6424; background: #f4ebd7; }
</style>
