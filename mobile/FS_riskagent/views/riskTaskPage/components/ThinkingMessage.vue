<template>
  <div class="normal-message thinging-message">
    <span>正在思考中，请稍后...</span>
    <van-loading
      size="18px"
      class="thinking-loading"
    />
  </div>
</template>

<script setup>
// 正在思考中的提示消息，用于 agent 运行中状态
</script>

<style scoped lang="scss">
.normal-message.thinging-message {
  padding: 24px !important;
}

.thinking-loading {
  display: inline-block;
  vertical-align: middle;
  color: #0d6edc;
}
</style>
