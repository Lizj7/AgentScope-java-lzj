<template>
  <div class="chat-bottom-bar">
    <div class="select-list">
      <!-- 智能体选择弹窗 -->
      <slot name="agent-select" />
      <!-- 联网搜索开关 -->
      <div
        class="chat-search-toggle"
        :class="{ active: isWebActive }"
        role="button"
        tabindex="0"
        :aria-pressed="isWebActive"
        :title="'联网搜索' + (isWebActive ? '（已开启）' : '')"
        @click="$emit('toggleWebSearch')"
      >
        <img
          class="icon-network"
          src="@/pages/FS_riskagent/assets/webSearch.svg"
          alt=""
        />
        <span class="label-text">联网搜索</span>
      </div>
    </div>
    <div class="flex-search">
      <!-- 文本/语音输入、发送/停止按钮、文件选择 -->
      <slot name="input" />
    </div>
    <!-- 底部提示文案（可选） -->
    <p v-if="tips" class="tips">{{ tips }}</p>
  </div>
</template>

<script setup>
defineProps({
  // 联网搜索是否开启
  isWebActive: {
    type: Boolean,
    default: false,
  },
  // 底部提示文案（不传则不展示）
  tips: {
    type: String,
    default: "",
  },
});

defineEmits(['toggleWebSearch']);
</script>

<style scoped lang="scss">
.chat-bottom-bar {
  margin: 16px 0;
  flex-shrink: 0;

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
    // 联网搜索按钮固定宽度，不参与等分
    .chat-search-toggle {
      flex: 0 0 170px;
      width: 170px;
    }
  }

  .flex-search {
    // ChatInputBar 公共组件自带样式，此处仅做容器布局
  }

  .tips {
    font-size: 20px;
    color: #666;
    text-align: center;
    font-weight: 200;
    user-select: none;
    -webkit-user-select: none;
    -moz-user-select: none;
    -ms-user-select: none;
  }
}

.chat-search-toggle {
  display: inline-flex;
  align-items: center;
  padding: 0px 20px 2px 15px;
  background-color: #ffffff;
  border-radius: 8px;
  cursor: pointer;
  user-select: none;
  transition: all 0.3s ease;
  color: #8695B0;
  font-size: 20px;
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.05);
  outline: none;
  overflow: hidden;

  .icon-network {
    font-size: 16px;
    margin-right: 8px;
    display: inline-block;
    flex-shrink: 0;
    color: inherit;
  }

  .label-text {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }

  &:hover {
    border-color: #1677ff;
    color: #1677ff;
  }

  &.active {
    background-color: #e6f4ff;
    border-color: #1677ff;
    color: #1677ff;
    box-shadow: 0 0 0 2px rgba(22, 119, 255, 0.2);
  }
}
</style>
