<script setup>
defineProps({ message: { type: String, required: true } })
</script>

<template>
  <p v-if="message" class="error-notice" role="alert">{{ message }}</p>
</template>

<style lang="scss" scoped>
.error-notice {
  margin: 8px 0;
  padding: 10px 12px;
  color: #9d382b;
  background: #f8e6e1;
  border-left: 3px solid #b54432;
  border-radius: 5px;
  font-size: 12px;
  white-space: pre-wrap;
  max-width: 96%;
}
</style>
