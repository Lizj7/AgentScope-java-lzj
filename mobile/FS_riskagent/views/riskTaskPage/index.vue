<template>
  <PageLayout>
    <template #header>
      <FSHeaderTagBar
        :titleText="conversation?.title || ''"
        :leftIcon="true"
        titleAlign="left"
        flexibleRight
        :rightText="tasks.length > 0 ? `工作台(${tasks.length})` : ''"
        textColor="#1d6fe2"
        @clickEvent="openWorkbench('board', 'current')"
      />
    </template>
    <div class="risk-task-page" v-fs-loading="{ show: loading, loadingText: '正在加载对话...' }">
      <!-- 主对话消息流（清爽对话 + 精简子任务卡片） -->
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

            <!-- 助手消息：主智能体 Markdown 正文 + 工具状态胶囊 + 1~N 子任务精简卡片 -->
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
                  :active="(overviewVisible || progressVisible) && activeTask?.id === subTask.id"
                  :queuePosition="taskMetaMap[subTask.id]?.queuePosition || 0"
                  :agentName="resolveAgentName(subTask)"
                  :activeAsyncJob="taskMetaMap[subTask.id]?.activeAsyncJob || subTask.active_async_job || null"
                  :stageNameMap="stageNameMap"
                  :toolNameMap="toolNameMap"
                  @open-progress="openTaskProgress($event, 'chat')"
                  @open-artifacts="openTaskArtifacts"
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

      <!-- 全屏视图一：独立全屏任务工作台（任务看板 | 工作区产物） -->
      <TaskOverviewView
        v-model:show="overviewVisible"
        :conversationId="conversation?.id || ''"
        :activeTask="activeTask"
        :allTasks="tasks"
        :taskMetaMap="taskMetaMap"
        :workspaceFiles="workspaceFiles"
        :stageNameMap="stageNameMap"
        :initialScope="overviewFileScope"
        :initialTab="overviewInitialTab"
        :scopeTick="overviewScopeTick"
        @select-task="selectWorkbenchTask"
        @open-progress="openTaskProgress($event, 'overview')"
        @cancel-task="handleCancelTask"
        @retry-task="handleRetryTask"
        @review-task="openHumanReview"
      />

      <!-- 全屏视图二：子标题执行进度页（阶段卡片列表 + 异步进度 + 默认折叠思考过程 + 产物/名单入口） -->
      <SubtaskProgressView
        v-model:show="progressVisible"
        :activeTask="activeTask"
        :taskMetaMap="taskMetaMap"
        :workspaceFiles="workspaceFiles"
        :activeAsyncJob="taskMetaMap[activeTask?.id]?.activeAsyncJob || activeTask?.active_async_job || null"
        :stageNameMap="stageNameMap"
        @close="closeTaskProgress"
        @cancel-task="handleCancelTask"
        @retry-task="handleRetryTask"
        @review-task="openHumanReview"
        @open-artifacts="openTaskArtifacts"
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
import AssistantMessageItem from './components/chat/AssistantMessageItem.vue';
import ThinkingMessage from './components/chat/ThinkingMessage.vue';
import MarkdownContent from '@/pages/FS_riskagent/component/Common/MarkdownContent.vue';
import SubtaskCard from './components/task/SubtaskCard.vue';
import TaskOverviewView from './components/drawer/TaskOverviewView.vue';
import SubtaskProgressView from './components/drawer/SubtaskProgressView.vue';
import HumanReviewDrawer from './components/drawer/HumanReviewDrawer.vue';
import FailedMessage from './components/chat/FailedMessage.vue';
import PopoverIndex from '@/pages/FS_riskagent/component/PopoverIndex.vue';
import ChatInputBar from '@/pages/FS_riskagent/component/ChatInputBar/index.vue';
import ChatBottomBar from '@/pages/FS_riskagent/component/Common/ChatBottomBar.vue';
import znticon from '@/pages/FS_riskagent/assets/znticon.svg';
import useAgentStore from '../../store/agent';
import { ref, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import UserMessageItem from './components/chat/UserMessageItem.vue';
import { useConversation } from '@/pages/FS_riskagent/composables/riskTaskPage/conversation/useConversation';
import { useDictData } from '@/pages/FS_riskagent/composables/riskTaskPage/common/useDictData';
import { useTaskPageInit } from '@/pages/FS_riskagent/composables/riskTaskPage/common/useTaskPageInit';
import { useWorkbenchDrawer } from '@/pages/FS_riskagent/composables/riskTaskPage/workbench/useWorkbenchDrawer';
import { useHumanReviewDrawer } from '@/pages/FS_riskagent/composables/riskTaskPage/review/useHumanReviewDrawer';
import { useMessageDisplay } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useMessageDisplay';
import { useModelSelect } from '@/pages/FS_riskagent/composables/riskScreening/useModelSelect';
import { useImageSelect } from '@/pages/FS_riskagent/composables/riskScreening/useImageSelect';

const agentStore = useAgentStore();
const route = useRoute();

const executionScrollRef = ref(null);
const popoverIndexRef = ref(null);
const chatInputBarRef = ref(null);
const loading = ref(true);
const input = ref('');

// 1. 模型/智能体/图片/字典基础能力
const { currenBigModel, currentAgent, onModelSelect, onAgentSelect } = useModelSelect({
  model: { modelName: 'deepseek-chat-v4', modelCode: 'deepseek-chat-v4' },
});
const { onSelectImage } = useImageSelect();
const { toolNameMap, stageNameMap, simpleAgentId, loadDictData } = useDictData();

// 2. 对话流、看板、轮询、SSE 与单子任务操作
const {
  conversation,
  taskBoard,
  workspaceFiles,
  tasks,
  taskMetaMap,
  activeToolLabel,
  loadingChat,
  placeholder,
  isSending,
  busy,
  generating,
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
  chatInputBarRef,
  executionScrollRef,
  agentStore,
  loading,
  input,
});

// 3. 任务工作台多视图状态（进度概览页 + 子标题执行进度页）
const {
  overviewVisible,
  progressVisible,
  overviewFileScope,
  overviewScopeTick,
  selectedTaskId,
  activeTask,
  openOverview,
  openTaskProgress,
  closeTaskProgress,
  selectWorkbenchTask,
} = useWorkbenchDrawer({ tasks });

const overviewInitialTab = ref('board');

function openWorkbench(tab = 'board', scope = 'current', task = activeTask.value) {
  overviewInitialTab.value = tab;
  openOverview(task, scope);
}

function openTaskArtifacts(task) {
  openWorkbench('files', 'current', task);
}

// 4. 人工确认底部抽屉状态
const {
  reviewVisible,
  reviewTask,
  reviewSubmitting,
  reviewError,
  openHumanReview,
  submitHumanReview,
} = useHumanReviewDrawer({ tasks, handleRespondInteraction });

// 5. 页面初始化
const { agents, loadAgents, initNewChat, initHistoryChat } = useTaskPageInit({
  loading,
  conversation,
  input,
  currenBigModel,
  currentAgent,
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
  padding: 0 24px 10px 24px;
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
