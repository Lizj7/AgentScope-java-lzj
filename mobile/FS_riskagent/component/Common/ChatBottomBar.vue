<template>
  <div class="chat-bottom-bar">
    <div class="select-list">
      <!-- 智能体选择弹窗 -->
      <slot name="agent-select" />
    </div>
    <div class="flex-search">
      <!-- 文本/语音输入、发送/停止按钮、文件选择 -->
      <slot name="input" />
    </div>
  </div>
</template>

<script setup>
</script>

<style scoped lang="scss">
.chat-bottom-bar {
  margin: 16px 0;
  flex-shrink: 0;
  padding-bottom: 10px;
  .select-list {
    display: flex;
    gap: 16px;
    // 穿透组件内部，让 .knowledg-select 撑满父容器并省略文字
    :deep(.knowledg-select) {
      width: 100%;
      .model-name {
        overflow: hidden;
        white-space: nowrap;
        text-overflow: ellipsis;
      }
    }
  }

  .flex-search {
    // ChatInputBar 公共组件自带样式，此处仅做容器布局
  }
}
</style>
