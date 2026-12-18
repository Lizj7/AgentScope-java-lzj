<template>
  <div class="chat-message-item">
    <div class="chat-message-avatar">
      <img
        class="agent-task-user"
        src="@/pages/FS_riskagent/assets/smart-child.svg"
        alt=""
      />
    </div>
    <div class="chat-message-content chat-message-content-user">
      <div class="chat-user-text">
        <span
          v-if="!message.task && message.agentId"
          style="color: #3992bc"
        >
          @{{
            agents.find((item) => item.id === message.agentId)
              ?.name + ' ' || "智能体"
          }}
        </span>
        <!-- 若为图片 -->
        <div v-if="message.filePath">
          <MessImgPreview :imgPath="message.filePath" />
        </div>
        <span v-else>
          {{ message.content === '新会话' ? '' : message.content }}
        </span>
        <van-loading
          v-if="loadingChat && isLastUserMessage"
          size="18px"
          class="user-loading"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import MessImgPreview from "@/pages/FS_riskagent/component/ImgPreviewList/MessImgPreview.vue";

defineProps({
  // 当前用户消息对象
  message: {
    type: Object,
    required: true,
  },
  // 智能体列表，用于展示 @智能体名称
  agents: {
    type: Array,
    default: () => [],
  },
  // 是否正在发送/加载中
  loadingChat: {
    type: Boolean,
    default: false,
  },
  // 当前消息是否为最后一条用户消息（用于控制 loading 展示）
  isLastUserMessage: {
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
    .agent-task-user {
      width: 64px;
      height: 64px;
    }
  }

  .chat-message-content {
    display: flex;
    flex-direction: column;
    margin-left: 16px;
  }

  .chat-message-content-user {
    padding: 0 24px;
    background: #d2e3ff;
    border: 1px solid rgba(230, 239, 250, 1);
    border-radius: 16px;
    max-width: calc(100vw - 180px); // 限制最大宽度，避免长英文串溢出右侧

    .chat-user-text {
      float: left;
      padding: 26px 0;
      font-family: PingFangSC-Regular;
      font-size: 28px;
      color: #333333;
      letter-spacing: 0;
      line-height: 36px;
      font-weight: 400;
      word-break: break-all;
      overflow-wrap: break-word;

      .user-loading {
        display: inline-block;
        vertical-align: middle;
        color: #0d6edc;
      }
    }
  }
}
</style>
