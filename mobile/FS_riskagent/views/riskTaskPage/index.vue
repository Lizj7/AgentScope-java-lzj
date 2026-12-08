<template>
  <PageLayout>
    <template #header>
      <FSHeaderTagBar
        :titleText="conversation?.title || ''"
        :leftIcon="true"
      />
    </template>
    <div class="risk-task-page" v-fs-loading="{ show: loading, loadingText: '正在加载对话...' }">
      <!-- 顶部紧凑任务状态汇总条（仅存在后台/历史子任务时显示，不占用纯聊天空间） -->
      <div
        v-if="tasks.length > 0"
        class="task-status-bar"
        @click="openWorkbench(activeTask, 'progress')"
      >
        <div class="status-bar-pills">
          <span v-if="boardCounts.running" class="bar-pill is-running">
            运行中 {{ boardCounts.running }}
          </span>
          <span v-if="boardCounts.queued" class="bar-pill is-queued">
            排队 {{ boardCounts.queued }}
          </span>
          <span v-if="boardCounts.waitingHuman" class="bar-pill is-waiting">
            待确认 {{ boardCounts.waitingHuman }}
          </span>
          <span v-if="boardCounts.succeeded" class="bar-pill is-done">
            已完成 {{ boardCounts.succeeded }}
          </span>
          <span v-if="boardCounts.failed" class="bar-pill is-failed">
            失败 {{ boardCounts.failed }}
          </span>
          <span
            v-if="
              !boardCounts.running &&
              !boardCounts.queued &&
              !boardCounts.waitingHuman &&
              !boardCounts.succeeded &&
              !boardCounts.failed
            "
            class="bar-pill is-neutral"
          >
            共 {{ tasks.length }} 个子任务
          </span>
        </div>
        <div class="status-bar-entry">
          <span>工作台 ({{ tasks.length }})</span>
          <van-icon name="arrow" />
        </div>
      </div>

      <!-- 主对话消息流（清爽对话 + 紧凑子任务卡片） -->
      <div class="chat-messages">
        <div ref="executionScrollRef" class="tab-scroll-container">
          <article
            v-for="message in conversation?.messages ?? []"
            :key="message.id"
            class="chat-message"
            :class="message.role"
          >
            <!-- 用户消息：头像 + @智能体名称 + 文本/图片内容 + 发送中 loading -->
            <UserMessageItem
              v-if="message.role === 'user'"
              :message="message"
              :agents="agents"
              :loadingChat="loadingChat"
              :isLastUserMessage="loadingChat && message === lastUserMessage"
            />

            <!-- 助手消息：主智能体 Markdown 正文 + 工具状态胶囊 + 1~N 子任务紧凑卡片 -->
            <AssistantMessageItem
              v-else
              :message="message"
              :showThinking="shouldShowThinking(message)"
              :hasMarkdown="Boolean(displayContent(message))"
              :showToolStatus="Boolean(message.status === 'pending' && activeToolLabel)"
              :hasSubtasks="messageSubtasks(message).length > 0"
            >
              <template #thinking>
                <ThinkingMessage />
              </template>

              <template #markdown>
                <MarkdownContent :content="displayContent(message)" class="normal-message" />
              </template>

              <template #tool-status>
                <div class="supervisor-tool-pill">
                  <van-loading size="14px" color="#1d6fe2" />
                  <span>{{ activeToolLabel }}…</span>
                </div>
              </template>

              <template #subtasks>
                <SubtaskCard
                  v-for="subTask in messageSubtasks(message)"
                  :key="subTask.id"
                  :task="subTask"
                  :active="workbenchVisible && activeTask?.id === subTask.id"
                  :queuePosition="taskMetaMap[subTask.id]?.queuePosition || 0"
                  :agentName="resolveAgentName(subTask)"
                  :stageNameMap="stageNameMap"
                  @select="openWorkbench(subTask, 'progress')"
                  @cancel="handleCancelTask"
                  @retry="handleRetryTask"
                  @review="openHumanReview"
                />
              </template>

              <template #failed>
                <FailedMessage
                  :message="message"
                  :showRetry="message.id === conversation.messages?.[conversation.messages.length - 1]?.id"
                  :busy="busy"
                  :generating="generating"
                  @retry="send(retryTarget(message))"
                />
              </template>
            </AssistantMessageItem>
          </article>
        </div>
      </div>

      <!-- 底部规范输入栏（样式保持规范不变；后台子任务运行期间不锁定输入） -->
      <ChatBottomBar
        class="risk-task-bottom"
        :isWebActive="isWebActive"
        @toggleWebSearch="toggleState"
      >
        <template #agent-select>
          <PopoverIndex
            ref="popoverIndexRef"
            :showText="true"
            clearable
            @handleModelClick="onAgentSelect"
            :allModelList="agents"
            :currenBigModel="currentAgent"
            :icon="znticon"
          />
        </template>
        <template #input>
          <ChatInputBar
            ref="chatInputBarRef"
            v-model="input"
            :isReply="isSending"
            :streamStatus="isSending"
            :placeholder="placeholder || '输入问题，主智能体将自动回答或调度分析'"
            :agentSelected="!!currentAgent.modelCode"
            @handleSend="handleInputSendText"
            @handleStopChat="stopChat"
            @handleModelClick="onModelSelect"
            @selectImage="onSelectImage"
          />
        </template>
      </ChatBottomBar>

      <!-- 底部滑出任务工作台抽屉（方案 A：多子任务切换 + 执行进度 / 工作区产物 / 排查名单） -->
      <TaskWorkbenchDrawer
        v-model:show="workbenchVisible"
        :initialTab="workbenchInitialTab"
        :conversationId="conversation?.id || ''"
        :activeTask="activeTask"
        :allTasks="tasks"
        :taskMetaMap="taskMetaMap"
        :workspaceFiles="workspaceFiles"
        :stageNameMap="stageNameMap"
        :analyzingTipIndex="analyzingTipIndex"
        @select-task="selectWorkbenchTask"
        @cancel-task="handleCancelTask"
        @retry-task="handleRetryTask"
        @review-task="openHumanReview"
      />

      <!-- 移动端人工确认抽屉（waiting_human） -->
      <HumanReviewDrawer
        v-model:show="reviewVisible"
        :task="reviewTask"
        :submitting="reviewSubmitting"
        :submitError="reviewError"
        @submit="submitHumanReview"
      />
    </div>
  </PageLayout>
</template>

<script setup>
import PageLayout from '@/pages/FS_riskagent/component/PageLayout.vue';
import FSHeaderTagBar from '@/pages/FS_riskagent/component/FSHeaderTagBar/index.vue';
import AssistantMessageItem from './components/AssistantMessageItem.vue';
import ThinkingMessage from './components/ThinkingMessage.vue';
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import SubtaskCard from './components/SubtaskCard.vue';
import TaskWorkbenchDrawer from './components/TaskWorkbenchDrawer.vue';
import HumanReviewDrawer from './components/HumanReviewDrawer.vue';
import FailedMessage from './components/FailedMessage.vue';
import PopoverIndex from '@/pages/FS_riskagent/component/PopoverIndex.vue';
import ChatInputBar from '@/pages/FS_riskagent/component/ChatInputBar/index.vue';
import ChatBottomBar from '@/pages/FS_riskagent/component/Common/ChatBottomBar.vue';
import znticon from '@/pages/FS_riskagent/assets/znticon.svg';
import useAgentStore from '../../store/agent';
import { ref, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import UserMessageItem from './components/UserMessageItem.vue';
import { useConversation } from '@/pages/FS_riskagent/composables/riskTaskPage/useConversation';
import { useAnalyzingTip } from '@/pages/FS_riskagent/composables/riskTaskPage/useAnalyzingTip';
import { useDictData } from '@/pages/FS_riskagent/composables/riskTaskPage/useDictData';
import { useTaskPageInit } from '@/pages/FS_riskagent/composables/riskTaskPage/useTaskPageInit';
import { useWorkbenchDrawer } from '@/pages/FS_riskagent/composables/riskTaskPage/useWorkbenchDrawer';
import { useHumanReviewDrawer } from '@/pages/FS_riskagent/composables/riskTaskPage/useHumanReviewDrawer';
import { useMessageDisplay } from '@/pages/FS_riskagent/composables/riskTaskPage/useMessageDisplay';
import { useModelSelect } from '@/pages/FS_riskagent/composables/riskScreening/useModelSelect';
import { useImageSelect } from '@/pages/FS_riskagent/composables/riskScreening/useImageSelect';
import { useWebSearch } from '@/pages/FS_riskagent/composables/riskScreening/useWebSearch';

const agentStore = useAgentStore();
const route = useRoute();

const executionScrollRef = ref(null);
const popoverIndexRef = ref(null);
const chatInputBarRef = ref(null);
const loading = ref(true);
const input = ref('');

// 1. 模型/智能体/图片/联网/字典基础能力
const { currenBigModel, currentAgent, onModelSelect, onAgentSelect } = useModelSelect({
  model: { modelName: 'deepseek-chat-v4', modelCode: 'deepseek-chat-v4' },
});
const { onSelectImage } = useImageSelect();
const { isWebActive, toggleState } = useWebSearch();
const { stageNameMap, simpleAgentId, loadDictData } = useDictData();

// 2. 对话流、看板、轮询、SSE 与单子任务操作
const {
  conversation,
  taskBoard,
  workspaceFiles,
  tasks,
  taskMetaMap,
  boardCounts,
  activeToolLabel,
  loadingChat,
  placeholder,
  isSending,
  busy,
  generating,
  shouldPoll,
  stopPolling,
  getMessageList,
  send,
  stopChat,
  retryTarget,
  handleInputSendText,
  handleCancelTask,
  handleRetryTask,
  handleRespondInteraction,
  scrollToEnd,
  schedule,
} = useConversation({
  currenBigModel,
  currentAgent,
  isWebActive,
  chatInputBarRef,
  executionScrollRef,
  agentStore,
  loading,
  input,
});

// 3. 任务工作台底部抽屉状态
const {
  workbenchVisible,
  workbenchInitialTab,
  selectedTaskId,
  activeTask,
  openWorkbench,
  selectWorkbenchTask,
} = useWorkbenchDrawer({ tasks });

// 4. 人工确认底部抽屉状态
const {
  reviewVisible,
  reviewTask,
  reviewSubmitting,
  reviewError,
  openHumanReview,
  submitHumanReview,
} = useHumanReviewDrawer({ tasks, handleRespondInteraction });

// 5. 分析提示轮播 & 页面初始化
const { analyzingTipIndex } = useAnalyzingTip(shouldPoll);

const { agents, loadAgents, initNewChat, initHistoryChat } = useTaskPageInit({
  loading,
  conversation,
  input,
  currenBigModel,
  currentAgent,
  isWebActive,
  chatInputBarRef,
  getMessageList,
  send,
  schedule,
  stopPolling,
  taskBoard,
  workspaceFiles,
  selectedTaskId,
});

// 6. 消息流渲染判定
const {
  lastUserMessage,
  messageSubtasks,
  displayContent,
  shouldShowThinking,
  resolveAgentName,
} = useMessageDisplay({
  conversation,
  agents,
  taskMetaMap,
  simpleAgentId,
  activeToolLabel,
});

onMounted(async () => {
  loading.value = true;
  loadDictData();
  await loadAgents();
  if (route.query.isNewChat) {
    initNewChat();
  } else {
    await initHistoryChat();
  }
  void scrollToEnd();
});
</script>

<style scoped lang="scss">
.page-layout {
  background: url('@/pages/FS_riskagent/assets/zntbg.png') top center no-repeat;
  background-size: cover;
}

.risk-task-page {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  user-select: none;
  -webkit-user-select: none;
  -webkit-touch-callout: none;

  :deep(*) {
    user-select: none;
    -webkit-user-select: none;
    -webkit-touch-callout: none;
  }

  :deep(.input-textarea),
  :deep(.input-textarea *) {
    user-select: text;
    -webkit-user-select: text;
    -webkit-touch-callout: none;
  }

  // 顶部紧凑任务状态条
  .task-status-bar {
    flex-shrink: 0;
    margin: 8px 24px 0;
    padding: 12px 20px;
    border-radius: 16px;
    background: rgba(255, 255, 255, 0.86);
    border: 1px solid rgba(214, 228, 250, 0.9);
    box-shadow: 0 4px 12px rgba(42, 122, 255, 0.08);
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;

    .status-bar-pills {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 10px;
      min-width: 0;
    }

    .bar-pill {
      font-size: 21px;
      font-weight: 600;
      padding: 4px 12px;
      border-radius: 999px;
      white-space: nowrap;

      &.is-running {
        background: #e8f3ff;
        color: #1d6fe2;
      }
      &.is-queued {
        background: #fff7e6;
        color: #d46b08;
      }
      &.is-waiting {
        background: #fff1e6;
        color: #cf5614;
      }
      &.is-done {
        background: #eaf8f0;
        color: #1a8a4b;
      }
      &.is-failed {
        background: #fff0f0;
        color: #cf2a2a;
      }
      &.is-neutral {
        background: #f2f4f7;
        color: #5b6d85;
      }
    }

    .status-bar-entry {
      flex-shrink: 0;
      display: inline-flex;
      align-items: center;
      gap: 4px;
      font-size: 23px;
      font-weight: 600;
      color: #2a7aff;
    }
  }

  .chat-messages {
    flex: 1;
    overflow: hidden;

    .tab-scroll-container {
      height: 100%;
      overflow-y: auto;
      padding-bottom: 24px;
    }
  }
}

.risk-task-bottom {
  padding: 0 24px;
}

.chat-message {
  padding: 36px 28px 0;

  .normal-message {
    max-width: calc(100vw - 140px);
    padding: 20px 24px;
    background-image: linear-gradient(
      104deg,
      rgba(229, 244, 255, 0.72) 0%,
      rgba(231, 232, 255, 0.72) 100%
    );
    border-radius: 16px;
    word-break: break-word;
    overflow-wrap: break-word;
  }

  .supervisor-tool-pill {
    display: inline-flex;
    align-items: center;
    gap: 10px;
    align-self: flex-start;
    padding: 10px 18px;
    border-radius: 999px;
    background: rgba(232, 243, 255, 0.92);
    border: 1px solid #c5ddff;
    font-size: 23px;
    color: #1d6fe2;
  }
}
</style>
