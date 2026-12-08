<template>
  <div class="chat-failure">
    <p role="alert">{{ message.error_message }}</p>
    <button
      v-if="showRetry"
      type="button"
      :disabled="busy || generating"
      @click="$emit('retry')"
    >
      重试此消息
    </button>
  </div>
</template>

<script setup>
const props = defineProps({
  // 当前消息对象
  message: {
    type: Object,
    required: true,
  },
  // 是否为最后一条消息（用于控制重试按钮展示）
  showRetry: {
    type: Boolean,
    default: false,
  },
  // 是否忙碌中（发送/生成中）
  busy: {
    type: Boolean,
    default: false,
  },
  // 是否正在生成中
  generating: {
    type: Boolean,
    default: false,
  },
});

defineEmits(['retry']);
</script>

<style scoped lang="scss">
.chat-failure {
  color: #c95348;
}
.chat-failure button {
  padding: 6px 12px;
  background: #fff;
  color: #b74f48;
  border: 1px solid #f2c2ba;
  border-radius: 5px;
  cursor: pointer;
}
</style>
