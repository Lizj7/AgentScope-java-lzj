<template>
  <div class="chat-message-item">
    <div class="chat-message-avatar">
      <img
        class="agent-task-robot"
        src="@/pages/FS_riskagent/assets/icon.png"
        alt=""
      />
    </div>
    <div class="chat-message-content chat-message-content-robot">
      <!-- 正在思考中提示（无正文且无子任务卡片时的兜底加载态） -->
      <slot v-if="showThinking" name="thinking" />

      <!-- 主智能体 Markdown 正文回复（与子任务卡片纵向共存，不再互斥） -->
      <slot v-if="hasMarkdown" name="markdown" />

      <!-- 主智能体实时工具调用提示胶囊 -->
      <slot v-if="showToolStatus" name="tool-status" />

      <!-- 本轮派发的 1~N 个子任务紧凑卡片 -->
      <div v-if="hasSubtasks" class="subtasks-wrapper">
        <slot name="subtasks" />
      </div>

      <!-- 发送失败提示与重试 -->
      <slot v-if="message.status === 'failed'" name="failed" />
    </div>
  </div>
</template>

<script setup>
defineProps({
  // 当前 assistant 消息对象
  message: {
    type: Object,
    required: true,
  },
  // 是否展示思考中兜底提示
  showThinking: {
    type: Boolean,
    default: false,
  },
  // 是否有可展示的 Markdown 正文
  hasMarkdown: {
    type: Boolean,
    default: false,
  },
  // 是否展示主智能体工具调用胶囊
  showToolStatus: {
    type: Boolean,
    default: false,
  },
  // 是否挂载了子任务卡片
  hasSubtasks: {
    type: Boolean,
    default: false,
  },
});
</script>

<style scoped lang="scss">
.chat-message-item {
  width: 100%;
  display: flex;
  align-items: flex-start;
  justify-content: flex-start;

  .chat-message-avatar {
    flex-shrink: 0;

    .agent-task-robot {
      width: 64px;
      height: 64px;
    }
  }

  .chat-message-content {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 16px;
    margin-left: 16px;
  }

  .subtasks-wrapper {
    display: flex;
    flex-direction: column;
    gap: 16px;
    width: 100%;
  }
}
</style>
