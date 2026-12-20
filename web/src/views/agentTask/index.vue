<template>
  <div
    v-loading="isMainLoad"
    :element-loading-text="'数据加载中...'"
    :class="[
      'agent-task-container', 
      emptyConversation ? 'container-height1' : 'container-height2'
    ]"
  >
      <div
          ref="layoutRef"
          :class="[
            isMainLoad ? 'agent-task-layout1' : 'agent-task-layout',
            { 'has-task': activeTask },
            { 'isPanelCollapse': panelCollapsed },
            { 'is-workbench-wide': activeTask && !panelCollapsed && workbenchExpandedWide },
            { 'is-resizing': isResizing }
          ]"
          :style="effectiveSplitLayoutStyle"
      >
        <section v-if="!isMainLoad" class="panel chat-main" :class="{ 'is-empty': emptyConversation }">
          <div class="chat-heading">
            <div class="chat-heading-left">
              <strong>{{ conversation?.title || '新对话' }}</strong>
              <span class="chat-mode-tag">Super-Agent</span>
            </div>
            <div class="chat-heading-right">
              <div v-if="tasks.length" class="chat-head-stats">
                <button
                  v-if="boardCounts.running"
                  type="button"
                  class="claw-stat-badge is-running"
                  title="点击在工作台筛选进行中任务"
                  @click="openBoardWithFilter('active')"
                >
                  运行中 {{ boardCounts.running }}
                </button>
                <button
                  v-if="boardCounts.queued"
                  type="button"
                  class="claw-stat-badge is-queued"
                  title="点击在工作台筛选进行中任务"
                  @click="openBoardWithFilter('active')"
                >
                  排队 {{ boardCounts.queued }}
                </button>
                <button
                  v-if="boardCounts.waitingHuman"
                  type="button"
                  class="claw-stat-badge is-waiting"
                  title="点击在工作台筛选待确认任务"
                  @click="openBoardWithFilter('waiting_human')"
                >
                  待确认 {{ boardCounts.waitingHuman }}
                </button>
                <button
                  v-if="boardCounts.succeeded"
                  type="button"
                  class="claw-stat-badge is-done"
                  title="点击在工作台筛选已完成任务"
                  @click="openBoardWithFilter('succeeded')"
                >
                  已完成 {{ boardCounts.succeeded }}
                </button>
                <button
                  v-if="boardCounts.failed"
                  type="button"
                  class="claw-stat-badge is-failed"
                  title="点击在工作台筛选异常中断任务"
                  @click="openBoardWithFilter('abnormal')"
                >
                  失败 {{ boardCounts.failed }}
                </button>
                <button
                  type="button"
                  class="workbench-toggle-btn"
                  :class="{ 'is-collapsed': panelCollapsed }"
                  @click="panelCollapsed = !panelCollapsed"
                >
                  <svg class="wb-toggle-icon" viewBox="0 0 16 16" fill="none" aria-hidden="true">
                    <rect x="1.5" y="2.25" width="13" height="11.5" rx="2" stroke="currentColor" stroke-width="1.4" />
                    <path d="M10.25 2.5V13.5" stroke="currentColor" stroke-width="1.4" />
                    <path
                      v-if="panelCollapsed"
                      d="M7.5 6L5.5 8L7.5 10"
                      stroke="currentColor"
                      stroke-width="1.4"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                    <path
                      v-else
                      d="M5.75 6L7.75 8L5.75 10"
                      stroke="currentColor"
                      stroke-width="1.4"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                  </svg>
                  <span>{{ panelCollapsed ? `任务工作台 (${tasks.length})` : '收起工作台' }}</span>
                </button>
              </div>
              <small v-else>自由对话 · 复杂排查自动并行调度子智能体</small>
            </div>
          </div>
          <div ref="messageList" class="chat-messages" aria-live="polite" aria-label="对话消息">
            <div v-if="emptyConversation" class="chat-empty">   
            <img
              class="agent-task-icon"
              src="@/assets/images/modules/agent/icon.png"
              alt=""
            />
            <h2>有什么可以帮你？</h2><p>直接发送消息即可对话。涉及复杂风险或舆情分析时，主智能体将自动派发专职子智能体后台并发执行，右侧工作台同步展示执行阶段与工作区产物在线预览。</p>
            </div>
            <div v-if="!emptyConversation" class="chat-transcript">
              <article
                v-for="message in conversation?.messages ?? []"
                :key="message.id"
                :data-message-id="message.id"
                class="chat-message"
                :class="[message.role, { 'is-locate-highlight': highlightedMessageId === message.id }]"
              >
                <div class="chat-message-avatar">
                 <img
                  v-if="message.role === 'user'"
                  class="agent-task-user"
                  src="@/assets/images/modules/menu/smart-child.svg"
                  alt=""
                />
                 <img
                  v-else
                  class="agent-task-robot"
                  src="@/assets/images/modules/agent/icon.png"
                  alt=""
                />
                </div>
                <div class="chat-message-content">
                  <small v-if="!message.task"><span v-if="message.role === 'user' && message.agentId"> · @{{ agents.find(item => item.id === message.agentId)?.name || '智能体' }}</span></small>
                  <p v-if="message.role === 'user'" class="chat-user-text">
                    <el-icon v-if="message.status === 'pending'" class="is-loading" :size="20">
                      <Loading />
                    </el-icon>
                    <template v-if="message.filePath && previewUrlMap[message.filePath]">
                      <el-image
                        :src="previewUrlMap[message.filePath]"
                        class="chat-user-image"
                        alt="附件图片"
                        :preview-src-list="[previewUrlMap[message.filePath]]"
                        preview-teleported
                        fit="cover"
                      />
                    </template>
                    <template v-else>{{ message.content }}</template>
                  </p>
                    <MarkdownContent
                      v-if="displayContent(message)"
                      :content="displayContent(message)"
                    />
                    <div
                      v-if="message.role === 'assistant' && message.status === 'pending' && activeToolLabel"
                      class="supervisor-tool-pill"
                    >
                      <el-icon class="is-loading" :size="14">
                        <Loading />
                      </el-icon>
                      <span>{{ activeToolLabel }}…</span>
                    </div>
                    <div v-if="messageTasks(message).length" class="message-task-grid">
                      <AgentTaskCard
                        v-for="subTask in messageTasks(message)"
                        :key="subTask.id"
                        :task="subTask"
                        :active="activeTask?.id === subTask.id"
                        :workbench-collapsed="panelCollapsed"
                        :queue-position="taskMetaMap[subTask.id]?.queuePosition || 0"
                        :agent-name="taskMetaMap[subTask.id]?.agentName || agents.find(a => a.id === subTask.agentId)?.name || ''"
                        :active-async-job="taskMetaMap[subTask.id]?.activeAsyncJob || subTask.active_async_job || null"
                        :tool-name-map="toolNameMap"
                        :stage-name-map="stageNameMap"
                        @refresh="refresh()"
                        @select="selectTask(subTask)"
                        @cancel="handleCancelTask(subTask)"
                      />
                    </div>
                    <!-- <details
                      v-if="
                        message.task &&
                        message.task.status !== 'succeeded' &&
                        message.content
                      "
                      class="chat-task-introduction"
                    >
                      <summary>查看任务说明</summary>
                      <MarkdownContent :content="message.content" />
                    </details> -->
                  <!-- <p v-if="message.status === 'pending'" class="form-hint">{{ message.role === 'user' ? '已发送，正在等待回复…' : '正在回复…' }}</p> -->
                  <div v-if="message.status === 'failed'" class="chat-failure">
                    <p role="alert">{{ message.error_message }}</p>
                    <button
                      v-if="message.id === conversation.messages?.[conversation.messages.length - 1]?.id"
                      type="button"
                      :disabled="busy || generating"
                      @click="send(retryTarget(message))"
                    >
                      重试此消息
              </button>
              </div>
                </div>
              </article>
              <p v-if="busy && !conversation?.messages?.some(message => message.status === 'pending')" class="form-hint" role="status">正在发送…</p>
            </div>
          </div>
          <form class="form chat-composer" aria-label="发送消息" @submit.prevent="send()">
            <div v-if="selectedAgent" class="chat-mention">
              @{{ selectedAgent.name }}
              <button
                type="button"
                :disabled="busy"
                aria-label="取消本轮智能体"
                @click="clearSelection"
              >
                ×
              </button>
            </div>
            <!-- <div v-if="picker" class="chat-agent-picker" aria-label="选择智能体">
              <button
                v-for="agent in candidates"
                :key="agent.id"
                type="button"
                @click="chooseAgent(agent)"
              >
                @{{ agent.name }}<small>{{ agent.description }}</small>
              </button>
              <p v-if="!candidates.length">
                没有匹配的智能体，仍可进行普通对话。
              </p>
            </div> -->
            <div v-if="attachedImages.length" class="chat-image-preview-list">
              <div
                v-for="(img, index) in attachedImages"
                :key="index"
                class="chat-image-preview-item"
              >
                <el-image
                  :src="img"
                  alt=""
                  :preview-src-list="attachedImages"
                  :initial-index="index"
                  preview-teleported
                  fit="cover"
                />
                <button
                  type="button"
                  class="chat-image-remove"
                  aria-label="删除图片"
                  @click="removeAttachedImage(index)"
                >
                  ×
                </button>
              </div>
            </div>
            <textarea ref="editor" 
              v-model="input" 
              :disabled="busy || loading || generating||attachedImages.length" 
              maxlength="12000" 
              rows="1" 
              placeholder="输入你的问题，如：恒大暴雷的影响、双减政策下对教育行业的冲击" 
              aria-label="消息内容" 
              @input="onInput" 
              @keydown="onKeydown" 
            />
            <div class="chat-toolbar">
              <div class="chat-agent-picker-wrapper" aria-label="选择智能体">
              <HzSelect 
                v-model="selectedAgentId" 
                :disabled="busy || loading || generating || !agents.length" 
                placeholder="@ 请选择智能体"
                class="agent-select"
                popper-class="agent-select-popper"
                :title="selectedAgent ? '@' + selectedAgent.name : '@ 请选择智能体'"
                @change="handleAgentChange"
              >
                <HzOption 
                  v-for="agent in candidates" 
                  :key="agent.id" 
                  :value="agent.id"
                  :label="agent.name"
                >
                  <div class="agent-option-content">
                    <span class="agent-name">@{{ agent.name }}</span>
                    <small class="agent-description">{{ agent.description }}</small>
                  </div>
                </HzOption>
              </HzSelect>
            </div>

              <div class="chat-send-options">
              <label class="chat-model">
                <img
                  class="chat-model-img"
                  src="@/assets/images/modules/agent/model.svg"
                  alt=""
                />
                <HzSelect v-model="modelName" :disabled="busy || generating" aria-label="聊天模型" :title="modelName || '聊天模型'">
                  <HzOption v-for="name in models" :key="name" :value="name">{{ name }}</HzOption>
                </HzSelect>
              </label>
              <button
                type="button"
                class="chat-photo-button"
                :disabled="busy || loading || generating"
                title="添加图片"
                @click="handleImageUpload"
              >
              <img
                class="agent-task-send"
                src="@/assets/images/modules/agent/photoAdd.svg"
                alt=""
              />
              </button>
              <input
                ref="imageInputRef"
                type="file"
                accept="image/*"
                style="display: none;"
                @change="onImageFileChange"
              />
              <button 
                class="chat-send-button" 
                :disabled="!canSend" 
                :aria-label="`${busy || generating ? '停止生成' : selectedAgent ? '发送并分析' : '发送'} ↑`" 
                :title="busy || generating ? '点击停止当前回复' : '发送消息（Ctrl / ⌘ + Enter）'"
              >
                <img
                  v-if="busy || generating"
                  class="agent-task-send"
                  src="@/assets/images/modules/agent/stop.svg"
                  alt=""
                />
                <img
                  v-else
                  class="agent-task-send"
                  src="@/assets/images/modules/agent/send.svg"
                  alt=""
                />
              </button>
            </div>
            </div>
            <ErrorNotice :message="error" />
          </form>
            <div v-if="emptyConversation" class="hot-topics-section">
              <div class="topics-card">
                <div class="card-header">
                  <div class="header-title-group">
                    <img
                      class="agent-task-hot"
                      src="@/assets/images/modules/agent/hot.svg"
                      alt=""
                    />
                    <span class="card-title">今日舆情热点</span>
                    <span class="card-subtitle">深度分析你关心的问题</span>
                  </div>
                </div>

                <div class="topics-grid">
                  <div v-for="(topic, index) in hotTopics" :key="index" class="topic-item" @click="useStarter(topic)">
                    <span class="topic-index" :class="{ 'highlight': index < 3 }">{{ index + 1 }}</span>
                    <span class="topic-text">{{ topic.title+topic.desc }}</span>
                    <span class="arrow-icon">↗</span>
                  </div>
                </div>
              </div>
            </div>
        </section>
        <div
          v-if="activeTask"
          class="split-resizer"
          :class="{ 'is-active': isResizing, 'is-hidden': panelCollapsed }"
          role="separator"
          aria-orientation="vertical"
          aria-label="拖动调整对话区与工作台宽度"
          title="拖动调整左右宽度，双击恢复默认比例"
          @mousedown="startResize"
          @dblclick="resetSplitRatio"
        >
          <span class="split-resizer-handle" />
        </div>
        <div v-if="activeTask" class="task-progress-cell">
          <TaskProgressPanel
            :id="conversationId"
            :task="activeTask"
            :all-tasks="tasks"
            :task-meta-map="taskMetaMap"
            :active-async-job="taskMetaMap[activeTask?.id]?.activeAsyncJob || activeTask?.active_async_job || null"
            :workspace-files="workspaceFiles"
            :tool-name-map="toolNameMap"
            :stage-name-map="stageNameMap"
            :collapsed="panelCollapsed"
            :board-filter="boardFilter"
            :board-expanded="boardExpanded"
            :board-height-ratio="boardHeightRatio"
            :expanded-wide="workbenchExpandedWide"
            :retrying-task-id="retryingTaskId"
            @toggle-collapse="panelCollapsed = !panelCollapsed"
            @select-task="selectTaskFromWorkbench"
            @cancel-task="handleCancelTask"
            @retry-task="handleRetryTask"
            @focus-review="focusHumanReview"
            @update:board-filter="setBoardFilter"
            @toggle-board-expand="toggleBoardExpanded"
            @update:board-height-ratio="setBoardHeightRatio"
            @reset-board-height="resetBoardHeight"
            @toggle-wide="toggleWorkbenchWide"
          />
        </div>
      </div>
</div>
</template>

<script setup>
import { computed, onMounted, onActivated, ref } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import useAgentStore from '@/stores/base/agent'
import ErrorNotice from '@/components/common/ErrorNotice.vue'
import MarkdownContent from '@/components/common/MarkdownContent.vue'
import AgentTaskCard from '@/components/sessions/AgentTaskCard.vue'
import TaskProgressPanel from '@/components/sessions/TaskProgressPanel.vue'
import { Loading } from '@element-plus/icons-vue'
import { useConversationDictAndTopics } from '@/composables/agentTask/metadata/useConversationDictAndTopics'
import { useAgentMention } from '@/composables/agentTask/input/useAgentMention'
import { useImageAttachment } from '@/composables/agentTask/input/useImageAttachment'
import { useMessageDisplay } from '@/composables/agentTask/conversation/useMessageDisplay'
import { useConversationTaskBoard } from '@/composables/agentTask/conversation/useConversationTaskBoard'
import { useConversationPolling } from '@/composables/agentTask/conversation/useConversationPolling'
import { useSplitPaneResize } from '@/composables/agentTask/layout/useSplitPaneResize'
import { useConversationChat } from '@/composables/agentTask/conversation/useConversationChat'

defineOptions({ name: "AgentTask" })
const agentStore = useAgentStore()
const { isMainLoad } = storeToRefs(agentStore)

const conversation = ref(null)
const input = ref('')
const busy = ref(false)
const loading = ref(false)
const error = ref('')
const editor = ref(null)
const messageList = ref(null)

// 用于桥接轮询与流式发送/看板的回调函数引用（保持各 composable 彻底解耦）
let applyFn = null
let refreshFn = null
let sendFn = null
let streamAbortFn = null

// 1. 基础元数据：字典、热点话题、模型与智能体列表
const {
  agents,
  models,
  modelName,
  toolNameMap,
  stageNameMap,
  hotTopics,
  loadDicts,
  loadHotTopics,
  loadModelsAndAgents
} = useConversationDictAndTopics({ error })

// 2. 消息流派生展示判定
const {
  emptyConversation,
  messageTasks,
  displayContent,
  retryTarget
} = useMessageDisplay({ conversation })

// 3. 多子任务看板、单页三段式工作台与消息反向定位
const {
  workspaceFiles,
  panelCollapsed,
  highlightedMessageId,
  boardFilter,
  boardExpanded,
  boardHeightRatio,
  workbenchExpandedWide,
  retryingTaskId,
  taskMetaMap,
  tasks,
  boardCounts,
  activeTask,
  setBoardFilter,
  toggleBoardExpanded,
  setBoardHeightRatio,
  resetBoardHeight,
  openBoardWithFilter,
  toggleWorkbenchWide,
  selectTask,
  selectTaskFromWorkbench,
  focusHumanReview,
  refreshTaskBoard,
  handleCancelTask,
  handleRetryTask,
  resetTaskBoard
} = useConversationTaskBoard({
  conversation,
  messageList,
  onAfterCancel: () => (refreshFn ? refreshFn() : undefined)
})

// 3.5 对话区与工作台拖动分栏调宽
const {
  layoutRef,
  isResizing,
  splitLayoutStyle,
  startResize,
  resetSplitRatio
} = useSplitPaneResize({
  activeTask,
  panelCollapsed
})

const effectiveSplitLayoutStyle = computed(() => {
  if (activeTask.value && !panelCollapsed.value && workbenchExpandedWide.value) {
    return {
      gridTemplateColumns: '0px 0px minmax(0, 1fr)'
    }
  }
  return splitLayoutStyle.value
})

// 4. 后台轮询与终态补拉产物
const {
  getGeneration,
  schedule,
  refresh,
  stopPolling
} = useConversationPolling({
  conversation,
  workspaceFiles,
  error,
  onApply: (val) => {
    if (applyFn) {
      applyFn(val)
    }
  },
  onRefreshTaskBoard: refreshTaskBoard,
  onStopExtra: () => {
    if (streamAbortFn) {
      streamAbortFn()
    }
  }
})
refreshFn = refresh

// 5. 输入区 @智能体 提及与输入框自适应
const {
  selectedAgent,
  selectedAgentId,
  candidates,
  useStarter,
  onInput,
  handleAgentChange,
  clearSelection,
  resetMentionState,
  onKeydown
} = useAgentMention({
  agents,
  input,
  editor,
  canSend: {
    get value() {
      return !loading.value && Boolean(modelName.value)
    }
  },
  onSend: () => {
    if (sendFn) {
      sendFn()
    }
  }
})

// 6. 图片附件上传与历史图片懒加载预览
const {
  imageInputRef,
  attachedImages,
  fileImagePath,
  previewUrlMap,
  handleImageUpload,
  onImageFileChange,
  removeAttachedImage,
  clearAttachedImages
} = useImageAttachment({
  conversation,
  busy,
  loading,
  generating: {
    get value() {
      return conversation.value?.status === 'running'
    }
  },
  error
})

// 7. 会话打开/新建、SSE 流式发送与停止控制
const {
  conversationId,
  activeToolLabel,
  generating,
  canSend,
  apply,
  newConversation,
  send
} = useConversationChat({
  agentStore,
  conversation,
  messageList,
  input,
  models,
  modelName,
  selectedAgent,
  attachedImages,
  fileImagePath,
  error,
  busy,
  loading,
  getGeneration,
  stopPolling,
  schedule,
  refresh,
  refreshTaskBoard,
  resetTaskBoard,
  resetMentionState,
  clearAttachedImages,
  registerStreamAbort: (fn) => {
    streamAbortFn = fn
  }
})
applyFn = apply
sendFn = send

onMounted(async () => {
  loading.value = true
  const current = getGeneration()
  loadDicts()
  loadHotTopics()
  await loadModelsAndAgents(() => current !== getGeneration())
  if (current === getGeneration()) {
    loading.value = false
  }
})

// keep-alive 重新激活时，如果 URL 无 conversation 参数但有缓存的对话，则重置为首页
const route = useRoute()
onActivated(() => {
  if (route.path === '/agentTask' && !route.query.conversation && conversation.value) {
    newConversation()
  }
})
</script>

<style lang="scss" scoped>
.agent-task-container {
  position: relative;
  display: flex;
  flex-direction: column;
  height: calc(100vh - 40px);
  box-sizing: border-box;
  background-color: #f7f9fc;
  padding: 14px 20px;
}

.container-height1 {}
.container-height2{}
  .agent-task-img { 
    display: grid; 
    place-items: center; 
    border-radius: 8px; 
    margin-right: 12px;
  }
  .agent-task-icon { 
    display: inline-grid;
    place-items: center;
    flex-shrink: 0;
  }
  .agent-task-tab{
    margin-right: 4px;
  }
  .agent-task-select{
    margin-left: 49px;
  }
  .gent-task-select{
    margin-left: 15px;
  }
  .agent-task-send{
    width: 32px;
    height: 32px;
    object-fit: contain;
    display: block;
  }
  .content { 
    padding-top: 0; 
  }

  .page-title {
    font-size: 20px;
    color: #409eff;
    margin: 0;
    font-weight: 600;
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .mode-switch {
    font-size: 12px;
    color: #909399;
    cursor: pointer;
  }

  .tab-bar {
    width: 100%;
    max-width: 1000px;
    margin: 0 auto 24px;
  }

  .tab-item {
    display: inline-block;
    padding: 8px 16px;
    font-size: 14px;
    color: #606266;
    border-bottom: 2px solid transparent;
    cursor: pointer;
  }

  .tab-item.active {
    color: #409eff;
    border-bottom-color: #409eff;
    font-weight: 500;
  }

  /* 交互区 */
  .interaction-zone {
    width: 100%;
    max-width: 800px;
    margin: 0 auto;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 20px 0;
    margin-bottom: 40px;
  }

.welcome-section {
  text-align: center;
  margin-bottom: 40px;
}

.robot-avatar {
  margin-bottom: 20px;
}

.avatar-img {
  width: 80px;
  height: 80px;
  border-radius: 50%;
  object-fit: cover;
  box-shadow: 0 4px 12px rgba(64, 158, 255, 0.2);
}

.welcome-title {
  font-size: 24px;
  color: #303133;
  margin: 0 0 12px 0;
  font-weight: 600;
}

.welcome-subtitle {
  font-size: 14px;
  color: #909399;
  margin: 0;
  line-height: 1.5;
}

/* 输入框区域 */
.input-wrapper {
  width: 100%;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.05);
  border: 1px solid #ebeef5;
  padding: 16px;
  box-sizing: border-box;
  position: relative;
  transition: all 0.3s;
}

.input-wrapper:focus-within {
  border-color: #409eff;
  box-shadow: 0 4px 20px rgba(64, 158, 255, 0.15);
}

.custom-textarea :deep(.el-textarea__inner) {
  border: none;
  box-shadow: none;
  resize: none;
  font-size: 15px;
  color: #303133;
  padding: 0;
  min-height: 80px;
}

.custom-textarea :deep(.el-textarea__inner)::placeholder {
  color: #c0c4cc;
}

.input-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #f2f6fc;
}

.footer-left {
  flex: 1;
}

.agent-select {
  width: 160px;
}

.agent-select :deep(.el-input__wrapper) {
  box-shadow: none;
  background-color: #f5f7fa;
  border-radius: 4px;
}

.footer-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.model-select {
  width: 130px;
}

.model-select :deep(.el-input__wrapper) {
  box-shadow: none;
  border: 1px solid transparent;
}

.model-select :deep(.el-input__inner) {
  color: #409eff;
  font-weight: 500;
}

.send-btn {
  width: 32px;
  height: 32px;
  padding: 0;
  border-radius: 50%;
  background-color: #409eff;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
}

.send-btn:hover {
  background-color: #66b1ff;
}

.send-arrow {
  color: #fff;
  font-size: 16px;
  font-weight: bold;
  line-height: 1;
}

/* 热点卡片区域 */
.hot-topics-section {
  flex-shrink: 0;
  gap: 0;
  width: calc(100% - 86px);
  max-width: 1055px;
  min-width: 580px;
  padding: 0px;
  border: 1px solid #edf0f6;
  border-radius: 13px;
  margin: clamp(24px, 3.8vh, 42px) auto 28px;
  box-shadow: 0 4px 14px rgba(87, 124, 170, 0.0392156863);
  background: linear-gradient(135deg, #f1f3ff, #eff7ff);
}

.topics-card {
  background: linear-gradient(135deg, #f1f3ff, #eff7ff);
  border-radius: 15px;
  padding: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.agent-task-layout{
  flex: 1; 
  min-height: 0; 
  display: grid; 
  grid-template-columns: minmax(0, 1fr); 
  grid-template-rows: minmax(0, 1fr); 
  gap: 22px;
  transition: gap 0.28s ease;

  .chat-main { 
    display: flex; 
    flex-direction: column; 
    padding: 0; 
    min-height: 0; 
    overflow: hidden; 
    height: 100%;
    border: 1px solid #e6edf7;
    border-radius: 12px;
    background: #ffffff;
  }
  .chat-heading { 
    display: flex; 
    align-items: center; 
    justify-content: space-between; 
    gap: 12px; 
    min-height: 54px; 
    padding: 10px 20px; 
    border-bottom: 1px solid #e7eef9; 
    flex-shrink: 0; 
    }
  .chat-heading strong { 
    font-size: 17px;
    line-height: 1.35;
    color: #162338;
    font-weight: 600; 
    overflow-wrap: anywhere; 
  }
  .chat-heading small { 
    color: #7d8da5; 
    font-size: 13px; 
  }
  .task-result-tabs { 
    display: flex; 
    padding: 3px; 
    border-radius: 8px; 
    background: #e7f0fc; 
  }
  .task-result-tabs button { 
    display: flex; 
    align-items: center; 
    gap: 6px; 
    padding: 6px 12px; 
    border: 0; 
    border-radius: 7px; 
    background: transparent; 
    color: #8092ab; 
    font-size: 13px; 
    cursor: pointer; 
    outline: none;
  }
  .task-result-tabs button.active { 
    color: #34465e; 
    background: white; 
    box-shadow: 0 1px 3px #7499bd0c; 
  }
  .task-result-tabs button:disabled, .report-download:disabled { 
    color: #a1aec2; 
    opacity: .55; 
    cursor: not-allowed !important; 
  }
  .task-result-tabs .ui-icon { 
    width: 14px; 
    height: 14px; 
    color: #48b9db; 
  }
  .report-download { 
    display: flex; 
    align-items: center; 
    gap: 5px; 
    padding: 6px 0; 
    border: 0; 
    background: transparent; 
    color: #329bc6; 
    font-size: 12px; 
    cursor: pointer; 
  }
  .report-download .ui-icon { 
    width: 14px; 
    height: 14px; 
  }

  .chat-messages { 
    flex: 1; 
    min-height: 0; 
    overflow-y: auto; 
    overscroll-behavior: contain; 
    padding: 24px; 
    scrollbar-width: thin; 
    scrollbar-color: #dce5ef transparent; 
  }
  .chat-empty { 
    text-align: center; 
    color: #737d8c; 
    padding: clamp(30px, 9vh, 120px) 16px 0; 
  }
  .chat-empty h2 { 
    margin: 20px 0 12px; 
    font-size: 28px; color: #25272b; 
    font-weight: 600; 
  }
  .chat-empty p { 
    margin: 0; 
    line-height: 1.7; 
    font-size: 16px; 
  }
  .chat-main.is-empty .chat-messages { 
    flex: 0 0 auto; 
    overflow: visible; 
    padding: 0; 
  }

  .chat-message { 
    display: grid; 
    grid-template-columns: 42px minmax(0, 1fr); 
    align-items: start; 
    gap: 16px; 
    max-width: 1150px; 
    margin: 0 auto 24px; 
    padding: 0; 
  }
  .chat-message-avatar { 
    width: 42px; 
    height: 42px; 
    display: grid; 
    place-items: center; 
    border-radius: 50%;
    background: #edf6ff; 
    color: #329bc6; 
    }
  .chat-message-avatar .agent-task-robot { 
    width: 42px; 
    height: 42px; 
  }
  .chat-message-avatar .agent-task-user{
    width: 42px;
    height: 42px;
  }
  .chat-message-content { 
    min-width: 0; 
    :deep(h1){
      font-size: 22px;
    }
  }
  .chat-message-content > small { 
    display: block; 
    margin-bottom: 8px; 
    color: #8c9ab0; 
    font-size: 12px; 
    }
  .chat-message.user .chat-message-content > small { 
    display: inline; 
    color: #329bc6; 
  }
  .chat-message.user .chat-user-text { 
    display: flex;
    align-items: center; 
  }
  .chat-user-image {
    max-width: 200px;
    max-height: 200px;
    border-radius: 8px;
    margin-top: 8px;
    object-fit: cover;
  }
  .chat-task-introduction { 
    margin-top: 16px; 
    color: var(--muted); font-size: 12px; 
  }
  .chat-task-introduction summary {
    cursor: pointer; 
  }
  .chat-message-content :deep(.markdown-content) { 
    max-width: 98%;
    font-size: 14px; 
    padding: 2px 0;
    border-radius: 0;
    line-height: 1.85;
    background: transparent;
    color: #223042;
    :deep(h1){
      font-size: 20px !important; 
    }
    pre{
      white-space: pre-wrap;
      word-break: break-all;
    }
    code{
      white-space: pre-wrap;
      word-break: break-all;
    }
    table {
        width: 100%;
        display: block;
        overflow-x: auto;
        border-collapse: collapse;
        margin: 8px 0;
    }
    th {
      background: #f7f9fc;
      font-weight: 600;
      color: #27384d;
    }
    th,td {
      padding: 7px 10px;
      border: 1px solid #e4ecf5;
    }
    .uid-trigger{
      color: #1890ff;
      cursor: pointer;
    }
  }
 
  .chat-task .stage-result-body .markdown-content {
    padding: 8px 16px;
    background: #FFF;
    border-radius: 7px;
  }
 .markdown-content {
    min-width: 0;
    line-height: 1.72;
  }

  .markdown-content table {
      width: 100%;
      display: block;
      overflow-x: auto;
      border-collapse: collapse;
  }

  .markdown-content th,
  .markdown-content td {
      padding: 7px 9px;
      border: 1px solid #dce7f8;
  }

  .markdown-content pre {
      max-width: 100%;
      padding: 12px;
      overflow: auto;
      background: #263a57;
      border-radius: 7px;
      color: #e6efff;
  }

  .markdown-content code {
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  }

  .markdown-content a {
    color: #329bc6;
    cursor: pointer;
  }
  .chat-task {
    margin-top: 8px;
  }
  :deep(.retryBtn){
    width: 126px;
    height: 28px;
    background: #EDF9FF;
    border: 1px solid rgba(57,146,188,0.3);
    border-radius: 6px;
    display: flex;
    align-items: center;
    padding: 0 10px;
    color: #3992BC;
    font-size: 13px;
    cursor: pointer;
    img{
      margin-right: 5px;
    }
  }
  .chat-task :deep(.chat-task-current) {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 14px;
    padding: 12px 20px;
    border: 0;
    border-radius: 8px;
    color: #435875;
    background: linear-gradient(100deg, #eaf6ff, #eeebff);
    cursor: pointer;
    text-align: left;
    outline: none;
    -webkit-appearance: none;

    span:first-child {
      color: #8c9eb8;
      font-size: 13px;
    }
    .ui-icon {
      width: 16px;
      height: 16px;
      margin-left: 8px;
      color: #24aff1;
    }
    strong {
      font-size: 13px;
    }
  }

  .chat-task :deep(.stage-results) { 
    // margin-top: 22px; 
    min-width: 0; 
    max-width: 96%;
    .stage-toolbar {
        display: flex;
        align-items: center;
        justify-content: space-between;
        background-image: linear-gradient(92deg, #EAF8FF 0%, #F2F2FF 100%);
        border-radius: 8px;
        height: 48px;
        padding: 0 16px;
        font-size: 15px;
        color: #5491FF;
        line-height: 24px;
        font-weight: 600;
    }
    .stage-toolbar h3 {
        margin: 0 0 0 8px;
    }
    .stage-toolbar button {
        margin-left: 6px;
        padding: 5px 8px;
        color: #567063;
        background: transparent;
        border: 1px solid #cdd8d0;
        border-radius: 6px;
        cursor: pointer;
        font-size: 9px;
    }
    .stage-toolbar .toolbar-left {
      display: flex;
      align-items: center;
    }
    .toggle-btn{
      margin-left: 6px;
      padding: 5px 8px;
      cursor: pointer;
      font-size: 13px;
      font-weight: normal;
      color: #3992BC;
      img{
        vertical-align: sub;
      }
    }
    .stage-timeline{
      margin-top: 12px;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .stage-result{
      background-image: linear-gradient(180deg, #EAF8FF 0%, #FFFFFF 100%);
      border: 1px solid rgba(230,239,250,1);
      border-radius: 8px;
      margin-bottom: 16px;
    }
    .stage-result-head {
      width: 100%;
      display: flex;
      align-items: center;
      background: #e4f4ff;
      justify-content: space-between;
      grid-template-columns: 8px minmax(0, 1fr) auto 28px;
      border: 1px solid transparent;
      padding: 10px 16px;
      outline: none;
      -webkit-appearance: none;
      cursor: pointer;

      b {
        color: #329bc6;
        font-size: 12px;
        font-weight: 400;
      }
      strong {
        margin: 0;
        font-size: 14px;
      }
     .stage-dot {
          width: 8px;
          height: 8px;
          background: #759184;
          border-radius: 50%;
          margin-right: 5px;
      }

      .stage-result.succeeded .stage-dot {
          background: #19b7b1;
      }

      .stage-result.failed .stage-dot {
          background: #b5523e;
      }

      .stage-summary {
          overflow: hidden;
          color: #8a9ab1;
          font-size: 10px;
          text-overflow: ellipsis;
          white-space: nowrap;
      }
      .task-state {
        display: inline-block;
        padding: 4px 8px;
        border-radius: 4px;
        font-size: 12px;
        line-height: 1.2;
        color: #758da9;
        background: #e6f1fc;
        // margin-right: 30px;
      }
      .task-stage-state{
        width: 200px;
        overflow: hidden;
        .task-state-img{
          vertical-align: sub;
        }
        .copy-btn{
          background: #329bc6;
          outline: none;
          border: 0;
          color: white;
          cursor: pointer;
          margin: 0px 15px 0 20px;
          padding: 2px 4px;
          display: inline-block;
          padding: 4px 8px;
          border-radius: 4px;
          font-size: 12px;
          line-height: 1.2;
        }
        .copy-btn:hover{
          background: #31B6AF;
        }
      }
      .task-state.waiting_human {
        color: white;
        background: linear-gradient(100deg, #ffa534, #ffd755);
        box-shadow: 0 2px 6px #f9ba462b;
      }

      .task-state.succeeded {
        color: white;
        background: linear-gradient(100deg, #78cf75, #8ae7c1);
      }

      .task-state.running {
        color: #4c89ff;
        background: #e8f1ff;
      }

      .task-state.failed {
        color: #df635c;
        background: #fff0ed;
      }
      .task-state.completed,.task-state.success {
        background: #31B6AF;
        border-radius: 4px;
        color: white;
      }
    }
    .stage-result-body{
      font-size: 13px;
      min-width: 0;
      border-top: 1px solid #edf0ed;
      .markdown-content {
        padding: 8px 16px;
        background: #FFF;
        border-radius: 7px;
        line-height: 2;
      }
        details {
          margin: 12px 0 10px 12px;
          margin-top: 12px;
        }
      summary {
          width: 125px;
          height: 28px;
          color: #8a9ab1;
          cursor: pointer;
          font-size: 10px;
          line-height: 2;
          border: 1px solid rgba(57,146,188,0.3);
          border-radius: 6px;
          -webkit-user-select: none;
          outline: none;
          display: flex;
          align-items: center;
          padding: 0 0 0 12px;
          img{
            margin-left: 8px;
          }
    }
      summary::-webkit-details-marker {
        display: none; 
      }
      details > summary::marker {
        display: none;
      }
      pre {
          max-height: 300px;
          padding: 12px;
          overflow: auto;
          color: #1F2B44;
          background: #F0F6FC;
          border-radius: 7px;
          font-size: 10px;
      }
    
    }
    .stage-summary-preview{
      margin: 12px;
      padding: 8px 15px;
      color: #4b617d;
      font-size: 13px;
      line-height: 1.7;
      background: #F0F6FC;
      border-radius: 8px;
      .stage-summary-label {
        display: block;
        font-weight: 600;
        color: #1f3252;
        margin-bottom: 4px;
      }
      .stage-summary-md {
        p {
          margin: 0 0 4px;
          &:last-child {
            margin-bottom: 0;
          }
        }
        ul, ol {
          margin: 0;
          padding-left: 18px;
        }
        li {
          margin: 2px 0;
        }
        strong {
          color: #162a4a;
          font-weight: 600;
        }
        code {
          padding: 1px 4px;
          border-radius: 4px;
          background: rgba(24, 144, 255, 0.08);
          color: #1d4ed8;
          font-size: 12px;
        }
      }
    }
  }
  .chat-task :deep(.chat-review-stage) { 
      margin-top: 16px;
      border: 1px solid #e0ecff;
      border-radius: 6px;
      overflow: hidden;
      display: none;
      header{
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        padding: 10px 20px;
        background: #e4f4ff;
        font-weight: 600;
      }
      .human-review {
        margin: 12px 16px 16px;
      }
  }
  :deep(.task-progress-outer){
    height: 100%;
    overflow: hidden;
    .task-progress-wrapper {
      height: 100%;
      overflow: hidden;
      opacity: 1;
      transform: translateX(0);
      transition: opacity 0.3s ease, transform 0.3s ease;
      .task-progress-inner {
        height: 100%;
        display: flex;
        flex-direction: column;
        overflow: hidden;
      }
      .task-panel-top {
        min-height: 200px;
        margin-bottom: 6px;
      }
      .task-panel-bottom {
        height: 100%;
      }
    }
    &.is-collapsed .task-progress-wrapper {
      opacity: 0;
      transform: translateX(100%);
    }
  }
  .task-progress-cell {
    height: 100%;
    position: relative;
    overflow: hidden;
    transition: opacity 0.28s ease, transform 0.28s ease;
  }
  .task-collapse-toggle,.task-collapse-toggle1 {
    position: absolute;
    top: 48%;
    cursor: pointer;
    z-index: 10;
    transition: opacity 0.3s ease;
  }
  .task-collapse-toggle:hover,.task-collapse-toggle1:hover {
    opacity: 0.7;
  }
  .task-collapse-toggle1{
    left: -28px;
    transform: translateY(-118%) rotate(180deg);
  }
  .task-collapse-toggle{
    left: -6px;
    transform: translateY(-118%) rotate(180deg);
  }
  :deep(.task-progress-panel){
    display: flex;
    flex-direction: column;
    min-height: 0;
    background: #fcfeffdf;
    border: 1px solid white;
    border-radius: 10px;
    overflow-y: auto;
    .task-progress-title {
      display: flex;
      align-items: center;
      justify-content: space-between;
      flex-shrink: 0;
      height: 55px;
      padding: 0 24px;
      border-bottom: 1px solid #e7eef9;
      font-size: 15px;
      font-weight: 600;
    }

    .task-progress-title>span {
      color: #8aa0bd;
      font-size: 14px;
      font-weight: 500;
    }
    .task-status-info {
      display: inline-flex;
      align-items: center;
    }
    .task-status-info > span:first-child {
      margin-right: 8px;
    }
    .task-status-info.is-running {
      color: #5c8eff;
    }
    .task-status-info.is-succeeded {
      color: #19b7b1;
    }
    .task-status-info.is-stopped {
      color: #e6a23c;
    }
    .task-status-info.is-failed {
      color: #f56c6c;
    }
    .task-push-btn {
      padding: 4px 14px;
      color: #fff;
      background: #329bc6;
      border: 0;
      border-radius: 6px;
      font-size: 12px;
      cursor: pointer;
      outline: none;
    }
    .task-push-btn:hover {
      background: #2687b3;
    }
    .task-progress-scroll{
        flex: 1;
        min-height: 0;
        padding: 16px;
        overflow: auto;
        scrollbar-width: thin;
        scrollbar-color: #dce5ef transparent;
    }
    .task-progress-txt{
      color:#1890ff;
      display: inline-block;
      width: 95%;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      padding: 2px 10px;
    }
    .task-progress-stage{
      margin-bottom: 16px;
      padding: 16px;
      border: 1px solid #dfebff;
      border-radius: 8px;
      background: white;
      cursor: pointer;
      header {
        display: flex;
        align-items: flex-end;
        .ui-icon {
          width: 15px;
          height: 15px;
          color: #809cc2;
          margin-right: 5px;
        }
      }
      .task-tool-header{
        margin-bottom:5px
      }
      strong {
        min-width: 0;
        overflow-wrap: anywhere;
        font-size: 13px;
        font-weight: 600;
      }
      header>span {
        margin-left: auto;
        flex-shrink: 0;
        color: #19b7b1;
        font-size: 12px;
      }
      time {
        display: block;
        margin: 8px 0 0 23px;
        color: #90a3c4;
        font-size: 11px;
      }
      .task-progress-node,.task-progress-other{
        position: relative;
        display: flex;
        align-items: flex-start;
        margin-top: 20px;
        font-size: 12px;
        line-height: 1.6;
        i {
          flex-shrink: 0;
          width: 10px;
          height: 10px;
          border: 2px solid #23c1b9;
          border-radius: 50%;
          margin: 4px 5px 0 0;
        }
        div {
          min-width: 0;
          flex: 1;
        }
        p {
          margin: 0;
          overflow-wrap: anywhere;
        }
        .task-progress-summary-md {
          color: #4b617d;
          p {
            margin: 0 0 3px;
            &:last-child {
              margin-bottom: 0;
            }
          }
          ul, ol {
            margin: 0;
            padding-left: 15px;
          }
          li {
            margin: 2px 0;
          }
          strong {
            color: #162a4a;
            font-weight: 600;
          }
          code {
            padding: 0 4px;
            border-radius: 3px;
            background: rgba(24, 144, 255, 0.08);
            color: #1d4ed8;
            font-size: 11px;
          }
        }
        small {
          display: block;
          margin-top: 5px;
          color: #9ba8bc;
          font-size: 11px;
        }
      }
      .waiting_human .task-progress-node small {
        color: #efaa37;
      }
    }
    .task-progress-stage.is-active {
      border-color: #1890ff; 
      background-color: #e6f7ff;
      box-shadow: 0 4px 16px rgba(24, 144, 255, 0.25);
      transform: scale(1.02);
      z-index: 10;
    }
    .task-progress-stage.running,
    .task-progress-stage.waiting_human {
      border-color: #6f98ff;
    }

    .task-progress-stage.failed {
      border-color: #f1b4ab;
    }
    .task-progress-stage.stopped header>span {
      color: #eaa027;
    }
    .task-progress-stage.waiting_human header>span {
      color: #eaa027;
    }

    .task-progress-stage.running header>span {
      color: #5c8eff;
    }

    .task-progress-stage.failed header>span {
      color: #df635c;
    }
    .task-analysis{
      display: flex;
      img,.el-icon{
        margin-right: 5px;
      }
    }
    .task-tool-log{
      min-height: 120px;
      margin-bottom: 0px;
      max-height: 125px;
      overflow-y: auto;
    }
  }
  :deep(.run-progress){
    margin: 20px 0;
    padding: 16px;
    background: #E6F1FA;
    border: 1px solid #e0ebfa;
    background-image: linear-gradient(114deg, #EAF8FF 0%, #F2F2FF 100%);
    border-radius: 8px;
    max-width: 96%;
    .progress-heading {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        justify-content: space-between;
        gap: 10px;
        margin-bottom: 12px;
        padding-left: 5px;
        h3 {
          margin: 0 24px 0 8px;
        }
        span {
          color: #8a9ab1;
          font-size: 11px;
        }
        .progress-heading-left{
          display: flex;
          align-items: center;

        }
    }
    .live-indicator {
      display: flex;
      align-items: center;
      gap: 7px;
    }

    .live-indicator i {
        width: 7px;
        height: 7px;
        background: #19b7b1;
        border-radius: 50%;
        animation: stream-pulse 1.4s infinite;
    }
    .copy-btn{
      background: #329bc6;
      outline: none;
      border: 0;
      color: #FFF !important;
      cursor: pointer;
      display: inline-block;
      padding: 4px 8px;
      border-radius: 4px;
      font-size: 12px !important;
      line-height: 1.2;
    }
    .copy-btn:hover{
      background: #31B6AF;
    }
    .progress-viewport {  
        max-height: 360px;
        overflow-y: auto;
        overflow-wrap: anywhere;
        // scrollbar-width: none; 
        -ms-overflow-style: none; 
        background: #FFF;
        padding: 0 10px;
        .tool-details {
            width: 100%;
            padding: 2px;
        }
        .markdown-content{
          max-width: 99%;
          background: #FFF;
        }
        .tool-details summary {
            display: flex;
            align-items: center;
            cursor: pointer;
            line-height: 2;
            list-style: none; 
            -webkit-user-select: none;
            outline: none;
        }
        .tool-details-bg{
          background: rgba(19,194,194,0.10);
          border-radius: 6px;
          padding: 2px 10px;
          display: flex;
          align-items: center;
          img{
            vertical-align: middle;
            margin-right: 7px;
          }
          .arrow-icons {
            display: inline-flex;
            align-items: center;
            justify-content: center;
            img{
              margin: 0 0 0 5px;
            }
          }
          .icon-closed {
            display: block;
          }
          .icon-opened {
            display: none;
          }
        }
        .tool-body-entry{
          padding: 8px;
          background: #F6F9FD;
          border-radius: 8px;
          pre{
            padding: 8px;
            border-radius: 4px;
            white-space: pre-wrap;
            word-break: break-word;
            overflow-x: auto;
            line-height: 1.5;
            tab-size: 2;
          }
        }
         pre{
            padding: 8px;
            border-radius: 4px;
            white-space: pre-wrap;
            word-break: break-word;
            overflow-x: auto;
            line-height: 1.5;
            tab-size: 2;
          }
        details > summary::-webkit-details-marker {
          display: none; 
        }
        details > summary::marker {
          display: none;
        }
        // .tool-details summary::before {
        //     content: '▸';
        //     font-size: 14px;
        //     margin: -2px 8px 0 2px;
        // }
        // .tool-details[open] summary::before {
        //   content: '▾';
        // }
        .tool-details[open] .icon-closed {
          display: none;
        }

        .tool-details[open] .icon-opened {
          display: block;
        }
        .tool-details summary small, 
        .tool-details summary .tool-icon{
            font-size: 18px;
            margin: 5px 0 0 13px;
        }
        .stream-wait {
            display: flex;
            align-items: center;
            gap: 10px;
            padding: 12px 0;
            color: #8a9ab1;
            font-size: 11px;
            .stream-dots {
                display: flex;
                gap: 4px;
            }

            .stream-dots i {
                width: 4px;
                height: 4px;
                background: #19b7b1;
                border-radius: 50%;
                animation: stream-pulse 1.4s infinite;
            }

            .stream-dots i:nth-child(2) {
                animation-delay: .2s;
            }

            .stream-dots i:nth-child(3) {
                animation-delay: .4s;
            }
        }
    }
    // .progress-viewport::-webkit-scrollbar {
    //   display: none;
    // }
  }
  :deep(.task-report-view){
    max-width: 1000px;
    margin: 0 auto;
    padding: 8px 20px;
    font-size: 14px;
    .empty {
      padding: 65px 20px;
      color: #84948e;
      text-align: center;
    }
    .ui-icon {
      width: 14px;
      height: 14px;
    }
    .markdown-content {
      min-width: 0;
      line-height: 2;
      h1{
        font-size: 21px;
      }
    }

    .markdown-content table {
        width: 100%;
        display: block;
        overflow-x: auto;
        border-collapse: collapse;
    }

    .markdown-content th,
    .markdown-content td {
        padding: 7px 9px;
        border: 1px solid #dce7f8;
    }

    .markdown-content pre {
        max-width: 100%;
        padding: 12px;
        overflow: auto;
        background: #263a57;
        border-radius: 7px;
        color: #e6efff;
    }

    .markdown-content code {
        font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    }

    .markdown-content a {
        color: #329bc6;
    }
  }
  :deep(.chat-review-stage){
      margin-top: 16px;
      border: 1px solid #e0ecff;
      border-radius: 6px;
      overflow: hidden;
      header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        padding: 10px 20px;
        background: #e4f4ff;
        font-weight: 600;
      }
      .human-review input,
      .human-review textarea,
      .human-review select {
        width: 100%;
        padding: 10px 12px;
        color: #34465e;
        background: #ffffff;
        border: 1px solid #ccdcf2;
        border-radius: 8px;
        resize: vertical;
      }
      .human-review {
        margin: 18px 0;
        padding: 20px;
        background: #fff8e9;
        border: 1px solid #d5ac71;
        border-radius: 11px;
        .review-heading{
          display: flex;
          align-items: flex-start;
          justify-content: space-between;
          gap: 16px;
        }
        small {
            color: #9a6b25;
            font-size: 9px;
            letter-spacing: .14em;
        }
        h3 {
            margin: 4px 0 0;
        }
        p {
            color: #705d42;
            font-size: 12px;
            line-height: 1.6;
        }
        label{
          display: flex;
          gap: 6px;
          color: #705d42;
          font-size: 12px;
        }
      }
      .review-mode-switch {
          width: fit-content;
          margin: 12px 0 14px;
          padding: 3px;
          display: flex;
          gap: 4px;
          background: #f1e7d3;
          border: 1px solid #dec9a5;
          border-radius: 9px;
      }

      .review-mode-switch button,
      .review-section-title button,
      .subject-card button,
      .company-list button,
      .relation-edit-list button {
          padding: 6px 9px;
          color: #81643d;
          background: transparent;
          border: 0;
          border-radius: 6px;
          cursor: pointer;
          font-size: 9px;
      }

      .review-mode-switch button.active {
          color: #65461d;
          background: #fffdf8;
          box-shadow: 0 1px 4px #7d603224;
          font-weight: 600;
      }

      .blocked-review {
          margin: 12px 0;
          padding: 13px;
          color: #824738;
          background: #f8e8e2;
          border-left: 3px solid #b65b43;
          border-radius: 6px;
      }

      .blocked-review>strong {
          display: block;
          margin-bottom: 8px;
          font-size: 11px;
      }

      .blocked-review article {
          padding: 6px 0;
          display: flex;
          flex-direction: column;
          gap: 3px;
          border-top: 1px solid #ead2c9;
          font-size: 10px;
      }

      .review-section {
          margin-top: 12px;
          overflow: hidden;
          background: #fffdf8;
          border: 1px solid #e3d3b5;
          border-radius: 9px;
      }

      .review-section-title {
          padding: 11px 13px;
          display: flex;
          align-items: center;
          justify-content: space-between;
          border-bottom: 1px solid #eadfc9;
      }

      .review-section-title h4 {
          margin: 0;
          font-size: 13px;
      }

      .review-section-title>div {
          display: flex;
          gap: 5px;
      }
      .scope-subject {
        display: flex;
        align-items: center;
        gap: 10px;
        min-height: 32px;
        input {
          width: auto;
        }
        strong {
          font-weight: 400;
        }
        span {
          margin-left: auto;
          color: #8395af;
          font-size: 12px;
        }
      }
      .subject-grid {
          padding: 12px;
          display: grid;
          grid-template-columns: 1fr 1fr;
          gap: 10px;
      }

      .subject-card {
          padding: 11px;
          background: #f4efe4;
          border: 1px solid transparent;
          border-radius: 7px;
      }

      .subject-card.primary {
          background: #fff8ea;
          border-color: #bf744e;
          box-shadow: inset 3px 0 #b75835;
      }

      .subject-card-head {
          margin-bottom: 8px;
          display: flex;
          align-items: center;
          justify-content: space-between;
          label {
              flex-direction: row;
              align-items: center;
          }
      }

      .subject-card-head 
      .subject-card-head input,
      .include-toggle input {
          width: auto;
      }

      .subject-card>label {
          margin-top: 7px;
      }

      .company-list,
      .relation-edit-list {
          padding: 10px;
          display: flex;
          flex-direction: column;
          gap: 7px;

          article {
              display: grid;
              grid-template-columns: 58px minmax(140px, 1fr) minmax(100px, .6fr) auto;
              align-items: center;
              gap: 7px;
          }
          article.excluded {
              opacity: .55;
          }
      }

      .include-toggle {
          flex-direction: row !important;
          align-items: center;
      }

      .relation-edit-list article {
          display: grid;
          grid-template-columns: 1fr auto 1fr .8fr auto;
          align-items: center;
          gap: 6px;
      }

      .review-actions {
          margin-top: 14px;
          display: flex;
          flex-wrap: wrap;
          gap: 8px;
      }

      .review-actions button {
          padding: 10px 14px;
          color: #fff;
          background: #329bc6;
          border: 0;
          border-radius: 7px;
          cursor: pointer;
          font-weight: 600;
      }

      .review-actions button.danger {
          background: #805349;
      }
      .evidence-gap {
          margin: 12px 0;
          padding: 13px;
          color: #705d42;
          background: #f4ecd9;
          border-left: 3px solid #c59a4d;
          border-radius: 6px;
          strong {
              display: block;
              font-size: 11px;
          }
          p {
              font-size: 11px;
              line-height: 1.6;
          }
          article {
              padding: 6px 0;
              display: flex;
              flex-direction: column;
              gap: 3px;
              border-top: 1px solid #dec9a5;
              font-size: 10px;
          }
      }
      button {
          font-size: 11px;
          padding: 8px;
          padding: 10px 14px;
          color: #fff;
          background: #329bc6;
          border: 0;
          border-radius: 7px;
          cursor: pointer;
          font-weight: 600;
      }
      button.danger {
          background: #805349;
      }
      .review-advanced-button {
        order: 2;
        display: flex;
        gap: 6px;
        align-items: center;
        color: #329bc6;
        border: 1px solid #329bc6;
        background: white;
      }
      .danger {
        order: 3;
        margin-left: auto;
      }
      .ui-icon {
        width: 15px;
        height: 15px;
      }
  }
  .chat-message.user { 
    grid-template-columns: minmax(0, 1fr) 42px; 
    margin-left: auto; 
  }
  .chat-message.user .chat-message-avatar { 
    grid-column: 2; 
    grid-row: 1; 
  }
  .chat-message.user .chat-message-content { 
    justify-self: end; 
    max-width: 85%; 
    padding: 12px 16px; 
    background: white; 
    border: 1px solid #edf1f7; 
    border-radius: 10px; 
    box-shadow: 0 2px 4px #466da205;
  }
  .chat-user-text { 
    margin: 0; 
    white-space: pre-wrap; 
    line-height: 1.7; 
  }
  .chat-failure { 
    color: #c95348; 
  }
  .chat-failure button { 
    padding: 6px 12px; 
    background: #fff; 
    color: #b74f48; 
    border: 1px solid #f2c2ba; 
    border-radius: 5px; cursor: pointer; 
  }
  }
  .agent-task-layout1{
    height: 92vh;
  }
  .form-hint { 
    padding: 0 12px; 
    max-width: 1150px;
    margin: 0 auto 24px;
  }
  .chat-composer.form {
    position: relative;
    flex-shrink: 0;
    gap: 0;
    width: calc(100% - 40px);
    max-width: 1055px;
    margin: 0 auto 14px;
    padding: 12px 14px 10px;
    background: white;
    border: 1px solid #e4ebf5;
    border-radius: 14px;
    box-shadow: 0 3px 12px rgba(87, 124, 170, 0.06);
    min-width: 0;
    transition: border-color 0.18s ease, box-shadow 0.18s ease;
  }

  .chat-composer.form textarea {
    width: 100%;
    min-height: 36px;
    max-height: 180px;
    padding: 4px 2px;
    border: 0;
    background: transparent;
    color: var(--ink);
    resize: none;
    font-size: 14.5px;
    line-height: 1.55;
    overflow-y: hidden;
  }

  .chat-composer.form textarea:focus {
    outline: none;
  }

  .chat-composer:focus-within {
    border-color: #b7d2ff;
    box-shadow: 0 4px 16px rgba(43, 107, 230, 0.09);
  }

  .chat-composer textarea::placeholder {
    color: #8ea2c5;
  }

  .chat-main:not(.is-empty) .chat-composer {
    margin-top: 8px;
  }

  .chat-toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 8px 10px;
    margin-top: 8px;
  }
  .chat-agent-picker-wrapper{
    display: flex;
  }
  .chat-send-options {
    display: flex;
    align-items: center;
    // gap: 12px;
    min-width: 0;
  }

  .chat-composer.form .agent-picker-trigger {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 28px;
    padding: 6px 12px;
    border-radius: 6px;
    color: #859ac0;
    background: white;
    font-size: 13px;
    font-weight: 400;
  }

  .agent-picker-trigger .ui-icon {
    width: 14px;
    height: 14px;
    transform: rotate(90deg);
    color: #92b9e2;
  }

  .agent-select-popper .el-select-dropdown__item{
    height: auto !important;
    white-space: normal !important;
    overflow: visible !important;
  }

  :deep(.agent-option-content) {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
    width: 380px;
    padding: 8px 12px; 
    .agent-name{
      width: 100%;
      color: #329bc6;
      font-weight: 500;
      font-size: 14px;
      line-height: 2;
      white-space: normal;
    }
    .agent-description{
      width: 100%;
      display: block;
      color: #909399;
      font-size: 12px;
      line-height: 1.5;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: normal !important;
      word-break: break-all;
      overflow-wrap: break-word;
    }
  }

  .chat-model {
    display: flex !important;
    align-items: center;
    flex-direction: row !important;
    gap: 6px !important;
    color: #329bc6 !important;
    .chat-model-img{
      width: 16px;
      height: 16px;
    }
  }

  .chat-model .ui-icon {
    width: 15px;
    height: 15px;
  }
  .chat-model .el-select{
    margin: 0 14px 0 8px;
  }
  .chat-composer.form .chat-model :deep(.el-select__wrapper) {
    width: 150px;
    min-width: 0;
    max-width: 150px;
    border: 0;
    background: transparent;
    color: #329bc6;
    font-size: 13px;
    cursor: pointer;
  }

  .chat-composer.form .chat-send-button:disabled {
    opacity: 1;
    border: 0;
  }
  .chat-send-button{
    border: 0;
    border-radius: 50%;
    cursor: pointer;
    width: 32px;
    height: 32px;
  }
  .chat-send-button .ui-icon {
    width: 22px;
    height: 22px;
    stroke-width: 2.6;
  }
  .chat-photo-button {
    border: 0;
    border-radius: 50%;
    cursor: pointer;
    background: transparent;
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 0;
    margin-right: 5px;
    outline: none;
  }
  .chat-photo-button:disabled {
    opacity: 0.5;
    cursor: not-allowed;
  }
  .chat-photo-button .agent-task-send {
    width: 36px;
    height: 36px;
    object-fit: contain;
  }

  .chat-keyboard-hint {
    position: absolute;
    bottom: -19px;
    left: 16px;
    color: #a8b5c8;
    font-size: 10px;
  }

  .chat-main.is-empty .chat-composer {
    margin: clamp(24px, 3.8vh, 42px) auto 0;
  }

  .chat-main.is-empty .chat-composer textarea {
    min-height: 44px;
  }

  .chat-image-preview-list {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-bottom: 8px;
  }
  .chat-image-preview-item {
    position: relative;
    width: 72px;
    height: 72px;
    border-radius: 8px;
    overflow: visible;
    img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      border-radius: 8px;
      cursor: pointer;
      border: 1px solid #edf0f6;
    }
    .chat-image-remove {
      position: absolute;
      top: -6px;
      right: -6px;
      width: 18px;
      height: 18px;
      border: 0;
      border-radius: 50%;
      background: #ff4d4f;
      color: #fff;
      font-size: 12px;
      line-height: 18px;
      text-align: center;
      padding: 0;
      cursor: pointer;
      box-shadow: 0 1px 3px rgba(0,0,0,0.2);
    }
  }
  .chat-image-lightbox {
    position: fixed;
    top: 0;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 9999;
    display: flex;
    align-items: center;
    justify-content: center;
    background: rgba(0, 0, 0, 0.7);
    img {
      max-width: 90%;
      max-height: 90%;
      object-fit: contain;
      border-radius: 8px;
    }
    .lightbox-close {
      position: absolute;
      top: 20px;
      right: 30px;
      width: 36px;
      height: 36px;
      border: 0;
      border-radius: 50%;
      background: rgba(255, 255, 255, 0.9);
      color: #333;
      font-size: 22px;
      line-height: 36px;
      text-align: center;
      cursor: pointer;
    }
  }

  .chat-mention {
    // width: fit-content;
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 8px;
    padding: 5px 10px;
    color: #329bc6;
    background: #eaf6ff;
    border-radius: 5px;
    font-size: 13px;
    display: inline-block;
    width: auto;
  }

  .chat-composer.form .chat-mention button {
    padding: 0;
    color: inherit;
    background: none;
    border: 0;
    margin-left: 5px;
    cursor: pointer;
  }

  .chat-agent-picker {
    position: absolute;
    left: 0;
    bottom: calc(100% + 8px);
    z-index: 5;
    width: min(420px, 100%);
    max-height: 260px;
    overflow: auto;
    padding: 8px;
    border: 1px solid #dce8fc;
    border-radius: 9px;
    background: white;
    box-shadow: 0 8px 28px #4675a61a;
  }

  .chat-composer.form .chat-agent-picker button {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 5px;
    width: 100%;
    padding: 10px;
    border-radius: 5px;
    background: transparent;
    color: #329bc6;
    text-align: left;
    font-weight: 400;
    cursor: pointer;
    border: 1px solid #dce8fc;
  }
  .chat-composer.form .chat-agent-picker button:hover {
    background: #eff7ff;
  }

  .chat-agent-picker small,
  .chat-agent-picker p {
    color: #7e91ac;
    font-size: 12px;
  }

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

  .chat-starters {
    position: relative;
    flex-shrink: 0;
    width: 1032px;
    margin: clamp(32px, 6vh, 64px) auto auto;
    padding: 18px 16px 16px;
    background: linear-gradient(135deg, #f1f3ff, #eff7ff);
    border-radius: 13px;
    overflow: hidden;
  }

  .chat-starters-heading {
    display: flex;
    align-items: flex-start;
    gap: 10px;
    margin-bottom: 26px;
  }

  .chat-starters h3 {
    margin: 0;
    color: #303746;
    font-size: 16px;
    font-weight: 500;
  }

  .chat-starters p {
    margin: 8px 0 0;
    color: #a5adbb;
    font-size: 11px;
  }

  .starter-spark {
    display: grid;
    place-items: center;
    width: 22px;
    height: 22px;
    color: white;
    background: linear-gradient(#ffb8c2, #ff6167);
    border-radius: 50%;
  }

  .starter-spark .ui-icon {
    width: 15px;
    height: 15px;
  }

  .chat-starters .starter-art {
    position: absolute;
    width: 88px;
    height: 88px;
    right: -10px;
    top: -6px;
    color: #d3dfff70;
    transform: rotate(8deg);
  }

  .chat-starters>button {
    position: relative;
    display: flex;
    align-items: center;
    gap: 10px;
    width: 100%;
    margin-top: 8px;
    padding: 10px 12px;
    border: 1px solid white;
    border-radius: 22px;
    background: #ffffffa8;
    color: #767e8a;
    text-align: left;
    font-size: 12px;
    cursor: pointer;
  }

  .chat-starters>button>span {
    color: #ff666f;
  }

  .chat-starters>button .ui-icon {
    width: 13px;
    height: 13px;
    margin-left: auto;
  }

  .chat-starters>button:hover {
    color: #329bc6;
    background: white;
  }

  .agent-task-layout.has-task { 
    grid-template-columns: minmax(0, 52.5fr) 14px minmax(0, 47.5fr);
    gap: 0px;
  }
  .agent-task-layout.isPanelCollapse{
    gap: 0px;
    grid-template-columns: minmax(0, 1fr) 0px 0px; 

    .task-progress-cell {
      opacity: 0;
      transform: translateX(30px);
    }
  }
  .agent-task-layout.is-workbench-wide {
    gap: 0px;
    grid-template-columns: 0px 0px minmax(0, 1fr);

    .chat-main {
      opacity: 0;
      pointer-events: none;
      overflow: hidden;
      padding: 0;
      border-width: 0;
    }

    .split-resizer {
      width: 0;
      opacity: 0;
      pointer-events: none;
      overflow: hidden;
    }
  }
  .agent-task-layout.is-resizing {
    transition: none !important;
    user-select: none;

    .task-progress-cell {
      transition: none !important;
    }

    iframe {
      pointer-events: none;
    }
  }
  .split-resizer {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 14px;
    height: 100%;
    cursor: col-resize;
    user-select: none;
    z-index: 4;
    transition: opacity 0.2s ease;

    &::before {
      content: '';
      position: absolute;
      top: 12px;
      bottom: 12px;
      left: 50%;
      width: 1px;
      transform: translateX(-50%);
      background: transparent;
      transition: background-color 0.16s ease;
    }

    &:hover::before,
    &.is-active::before {
      background: rgba(59, 126, 255, 0.28);
    }

    &:hover .split-resizer-handle,
    &.is-active .split-resizer-handle {
      width: 4px;
      height: 52px;
      background: #3b7eff;
      box-shadow: 0 0 0 2px rgba(59, 126, 255, 0.16);
    }

    &.is-hidden {
      width: 0;
      opacity: 0;
      pointer-events: none;
      overflow: hidden;
    }
  }
  .split-resizer-handle {
    width: 3px;
    height: 36px;
    border-radius: 999px;
    background: #d4e0ef;
    transition: all 0.16s ease;
  }
  .header-title-group {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .fire-icon {
    font-size: 18px;
  }

.card-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin: 0 32px 0 12px;
}

.card-subtitle {
  font-size: 12px;
  color: #909399;
}

.doc-icon {
  font-size: 24px;
  opacity: 0.8;
}

.topics-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(292px, 1fr));
  gap: 12px;
}

.topic-item {
  background: #fff;
  padding: 10px 16px;
  border-radius: 20px;
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  transition: transform 0.2s;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.03);
}

.topic-item:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.06);
}

.topic-index {
  font-size: 12px;
  color: #909399;
  font-weight: 500;
  min-width: 16px;
}

.topic-index.highlight {
  color: #f56c6c;
  font-weight: 700;
}

.topic-text {
  font-size: 13px;
  color: #606266;
  flex: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.arrow-icon {
  font-size: 12px;
  color: #909399;
  opacity: 0.5;
}

@media (max-width: 1010px) {
  .hot-topics-section {
    max-width: 100%;
    min-width: 280px!important;
    padding: 24px 12px 16px 12px;
  }


  .header-title-group {
    flex-wrap: wrap;
  }
  .card-subtitle {
    display: none;
  }

  .topics-grid {
    grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
    gap: 8px;
  }

  .topic-item {
    padding: 8px 12px;
    border-radius: 16px;
  }
}

@mixin toolbar-icon-only {
  .chat-composer {
    min-width: 280px !important;
  }
  .chat-model :deep(.el-select__wrapper) {
    width: 50px !important;
  }
  .agent-select {
    width: 40px;
  }
  :deep(.el-select__wrapper) {
    padding: 0 8px;
    justify-content: center;
  }
  .agent-select :deep(.el-select__selected-item) {
    font-size: 0;
    line-height: 0;
  }

  .chat-model .el-select {
    margin: 0 4px 0 4px;
  }
  :deep(.el-select__wrapper) {
    width: 40px;
    min-width: 40px;
    max-width: 40px;
    padding: 0 8px;
    justify-content: center;
  }
  :deep(.el-select__selected-item) {
    font-size: 0;
    line-height: 0;
  }
}

@media (max-width: 915px) {
  @include toolbar-icon-only;
}

@media (max-width: 1200px) {
  .has-task {
    @include toolbar-icon-only;
  }
}

/* Claw 子任务实时状态栏与多任务并发卡片布局 */
.claw-task-board-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
  padding: 8px 20px;
  background: linear-gradient(90deg, #f4f8ff, #f9fcff);
  border-bottom: 1px solid #e3edf9;
  flex-shrink: 0;
}

.claw-board-stats {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.claw-board-label {
  font-size: 12px;
  font-weight: 600;
  color: #365070;
  margin-right: 4px;
}

.chat-heading-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.chat-mode-tag {
  font-size: 12px;
  font-weight: 600;
  padding: 2px 9px;
  border-radius: 999px;
  background: #f0f5ff;
  color: #2b6be6;
  flex-shrink: 0;
}

.chat-heading-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.chat-head-stats {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.workbench-toggle-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid #bfd6ff;
  background: #eef5ff;
  color: #1961d4;
  font-size: 13px;
  font-weight: 500;
  line-height: 1.2;
  padding: 6px 12px;
  border-radius: 8px;
  cursor: pointer;
  margin-left: 4px;
  transition: all 0.16s ease;

  .wb-toggle-icon {
    width: 15px;
    height: 15px;
    flex-shrink: 0;
  }

  &:hover {
    border-color: #3b7eff;
    color: #1050ba;
    background: #dcebff;
  }

  &.is-collapsed {
    border-color: #2b6be6;
    background: #2b6be6;
    color: #ffffff;
    box-shadow: 0 2px 8px rgba(43, 107, 230, 0.22);

    &:hover {
      border-color: #1d5cd4;
      background: #1d5cd4;
      color: #ffffff;
    }
  }
}

.claw-stat-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  border: 1px solid transparent;
  cursor: pointer;
  transition: transform 0.12s ease, border-color 0.15s ease, filter 0.15s ease;

  &:hover {
    filter: brightness(0.96);
    border-color: currentColor;
  }

  &.is-running { background: #e6f2ff; color: #1a6ce2; }
  &.is-queued { background: #fff7e6; color: #d46b08; }
  &.is-waiting { background: #fff0e6; color: #cf5614; }
  &.is-done { background: #e9f8ef; color: #19874a; }
  &.is-failed { background: #ffeded; color: #cc2b2b; }
}

.claw-board-chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.claw-task-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 210px;
  padding: 3px 10px;
  border-radius: 999px;
  border: 1px solid #d5e4f7;
  background: #ffffff;
  color: #374f6b;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    border-color: #4b8bff;
    color: #1659c7;
  }
  &.active {
    background: #eaf2ff;
    border-color: #3b7eff;
    color: #1659c7;
    font-weight: 600;
  }
}

.claw-chip-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #9aa8bd;

  &.dot-running,
  &.dot-waiting_async_job { background: #2678f3; }
  &.dot-queued { background: #e68a00; }
  &.dot-waiting_human { background: #ef6c00; }
  &.dot-succeeded { background: #1ea85a; }
  &.dot-failed { background: #df3232; }
}

.claw-chip-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.claw-chip-pos {
  font-size: 11px;
  color: #d46b08;
  font-weight: 600;
}

.supervisor-tool-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  padding: 5px 12px;
  border-radius: 999px;
  background: #eef5ff;
  border: 1px solid #d4e6ff;
  color: #2160c4;
  font-size: 12px;
}

.message-task-grid {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 10px;
  max-width: 96%;
}

.chat-message.is-locate-highlight {
  scroll-margin-top: 12px;

  .chat-user-text,
  .chat-message-content {
    animation: chatLocatePulse 2s ease-out;
  }
}

.chat-message {
  scroll-margin-top: 12px;
}

@keyframes chatLocatePulse {
  0% {
    box-shadow: 0 0 0 3px rgba(42, 114, 240, 0.35);
    border-radius: 10px;
  }
  45% {
    box-shadow: 0 0 0 4px rgba(42, 114, 240, 0.2);
    border-radius: 10px;
  }
  100% {
    box-shadow: 0 0 0 0 rgba(42, 114, 240, 0);
    border-radius: 10px;
  }
}
</style>

<style lang="scss">
/* 隐藏 el-image 预览中的旋转等操作按钮 */
.el-image-viewer__actions {
  display: none !important;
}
</style>
