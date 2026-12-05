<template>
  <div
    v-loading="isMainLoad"
    :element-loading-text="'数据加载中...'"
    :class="[
      'agent-task-container', 
      emptyConversation ? 'container-height1' : 'container-height2'
    ]"
  >
      <header class="agent-task-header">
          <img
          class="agent-task-img"
          src="@/assets/images/modules/agent/task.png"
          alt=""
        />
        <h1>智能体任务</h1>
      </header>

      <div :class="[
          isMainLoad ? 'agent-task-layout1' : 'agent-task-layout',
          { 'has-task': activeTask },
          { 'isPanelCollapse': panelCollapsed}
      ]">
        <section v-if="!isMainLoad" class="panel chat-main" :class="{ 'is-empty': emptyConversation }">
          <div class="chat-heading">
            <div class="chat-heading-left">
              <strong>{{ conversation?.title || '新对话' }}</strong>
              <span class="chat-mode-tag">Super-Agent</span>
            </div>
            <div class="chat-heading-right">
              <div v-if="tasks.length" class="chat-head-stats">
                <span v-if="boardCounts.running" class="claw-stat-badge is-running">运行中 {{ boardCounts.running }}</span>
                <span v-if="boardCounts.queued" class="claw-stat-badge is-queued">排队 {{ boardCounts.queued }}</span>
                <span v-if="boardCounts.waitingHuman" class="claw-stat-badge is-waiting">待确认 {{ boardCounts.waitingHuman }}</span>
                <span v-if="boardCounts.succeeded" class="claw-stat-badge is-done">已完成 {{ boardCounts.succeeded }}</span>
                <span v-if="boardCounts.failed" class="claw-stat-badge is-failed">失败 {{ boardCounts.failed }}</span>
                <button
                  type="button"
                  class="workbench-toggle-btn"
                  @click="panelCollapsed = !panelCollapsed"
                >
                  {{ panelCollapsed ? `展开工作台 (${tasks.length})` : '收起工作台' }}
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
                        :queue-position="taskMetaMap[subTask.id]?.queuePosition || 0"
                        :agent-name="taskMetaMap[subTask.id]?.agentName || agents.find(a => a.id === subTask.agentId)?.name || ''"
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
              rows="2" 
              placeholder="你可以这样问我:
恒大暴雷的影响、双减政策下对教育行业的冲击" 
              aria-label="消息内容" 
              @input="onInput" 
              @keydown="onKeydown" 
            />
            <div class="chat-toolbar">
              <!-- <HzButton 
                type="button" 
                class="secondary agent-picker-trigger" 
                :disabled="busy || loading || generating || !agents.length" 
                :aria-expanded="picker" 
                @click="showPicker"
              >
                @ 选择智能体
                <img
                  class="agent-task-select"
                  src="@/assets/images/modules/agent/select.svg"
                  alt=""
                />
              </HzButton> -->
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
              <!-- <p v-if="!candidates.length" class="empty-state">
                没有匹配的智能体，仍可进行普通对话。
              </p> -->
              <div 
                class="chat-search-toggle" 
                :class="{ active: isWebActive }"
                role="button"
                tabindex="0"
                :aria-pressed="isWebActive"
                :title="'联网搜索' + (isWebActive ? '（已开启）' : '')"
                @click="toggleState"
              >
                <!-- <span class="icon-network">🌐</span> -->
                <img
                  class="icon-network"
                  src="@/assets/images/modules/agent/webSearch.svg"
                  alt=""
                />
                <span class="label-text">联网搜索</span>
              </div>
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
        <div v-if="activeTask" class="task-progress-cell">
          <TaskProgressPanel
            :id="conversationId"
            :task="activeTask"
            :all-tasks="tasks"
            :task-meta-map="taskMetaMap"
            :workspace-files="workspaceFiles"
            :tool-name-map="toolNameMap"
            :stage-name-map="stageNameMap"
            :collapsed="panelCollapsed"
            @toggle-collapse="panelCollapsed = !panelCollapsed"
            @select-task="selectTaskFromWorkbench"
            @cancel-task="handleCancelTask"
          />
        </div>
      </div>
</div>
</template>

<script setup>
import { computed, nextTick, onMounted, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from "vue-router";
import { storeToRefs } from 'pinia';
import useAgentStore from "@/stores/base/agent";
import ErrorNotice from "@/components/common/ErrorNotice.vue";
import MarkdownContent from "@/components/common/MarkdownContent.vue";
import AgentTaskCard from "@/components/sessions/AgentTaskCard.vue";
import TaskProgressPanel from "@/components/sessions/TaskProgressPanel.vue";
import { Loading } from '@element-plus/icons-vue';
import { ElMessage } from 'element-plus';
import {
  agentList,
  agentModel,
  agentConversation,
  agentCreate,
  agentSend,
  agentConversationById,
  agentWhiteList,
  agentStop,
  uploadImage,
  previewFile,
  imageParserRcognize,
  listConversationTasks,
  cancelConversationTask,
  listConversationWorkspaceFiles
} from "@/apis/agent";
import { getSelectLists } from "@/apis/common";
import { v4 as uuidv4 } from 'uuid';
const route = useRoute();
const router = useRouter();
const conversation = ref(null)
const agents = ref([])
const models = ref([])
const modelName = ref('')
const input = ref('')
const selectedAgent = ref(null)
const busy = ref(false)
const loading = ref(false)
const error = ref('')
const picker = ref(false)
const query = ref('')
const mentionStart = ref(-1)
const mentionEnd = ref(-1)
const editor = ref(null)
const messageList = ref(null)
const pendingSend = ref(null)
const historyQuery = ref('')
const selectedTaskId = ref('')
const highlightedMessageId = ref('')
let highlightTimer = null
const selectedAgentId = ref(null);
const taskBoard = ref(null);
const workspaceFiles = ref([]);
const activeToolLabel = ref('');
const toolNameMap = ref({});
const stageNameMap = ref({});
const isWebActive = ref(false);
const panelCollapsed = ref(false);
const imageInputRef = ref(null);
const attachedImages = ref([]);
const fileImagePath = ref('')
const previewUrlMap = ref({});
// 热点数据
const hotTopics = ref([
  { title: '恒大暴雷事件影响',desc:'' },
  { title: '霍尔木兹海峡封闭',desc:'' },
  { title: '标题名称示例',desc:'' },
  { title: '舆情热点事件分析报告名称示例占位...',desc:'' },
  { title: '舆情事件分析名称占位',desc:'' }
]);
const agentStore = useAgentStore(); 
const { isNewChat, chatHistoryId, conversations, isMainLoad } = storeToRefs(agentStore);
const emptyConversation = computed(() => !conversation.value?.messages?.length)
const messageTasks = (message) => {
  if (!message) {
    return []
  }
  if (Array.isArray(message.tasks) && message.tasks.length > 0) {
    return message.tasks
  }
  return message.task ? [message.task] : []
}
const taskMetaMap = computed(() => {
  const map = {}
  for (const item of taskBoard.value?.tasks ?? []) {
    map[item.sessionId] = {
      queuePosition: item.queuePosition || 0,
      agentName: item.agentName || '',
      artifacts: item.artifacts || []
    }
  }
  return map
})
const tasks = computed(() => {
  const seen = new Map()
  for (const message of conversation.value?.messages ?? []) {
    for (const t of messageTasks(message)) {
      if (t?.id) {
        seen.set(t.id, t)
      }
    }
  }
  for (const item of taskBoard.value?.tasks ?? []) {
    if (item?.sessionId && !seen.has(item.sessionId) && item.detail) {
      seen.set(item.sessionId, item.detail)
    }
  }
  return [...seen.values()]
})
const boardCounts = computed(() => {
  const counts = { running: 0, queued: 0, waitingHuman: 0, succeeded: 0, failed: 0 }
  for (const t of tasks.value) {
    if (t.status === 'running') {
counts.running++
} else if (t.status === 'queued') {
counts.queued++
} else if (t.status === 'waiting_human') {
counts.waitingHuman++
} else if (t.status === 'succeeded') {
counts.succeeded++
} else if (t.status === 'failed') {
counts.failed++
}
  }
  return counts
})
const activeTask = computed(() => {
  if (selectedTaskId.value) {
    const selected = tasks.value.find(task => task.id === selectedTaskId.value);
    if (selected) {
      return selected;
    }
  }
  return tasks.value.length > 0 ? tasks.value[tasks.value.length - 1] : undefined;
})
const conversationId = computed(() => conversation.value?.id)

function selectTask(task) {
  selectedTaskId.value = task.id
  panelCollapsed.value = false
}

/**
 * 查找指定子任务对应的中间对话栏提问消息（优先匹配同 requestId 的 user 消息，其次向前找紧邻的 user 消息，兜底返回挂载该任务的 assistant 消息）。
 */
function findPromptMessageForTask(taskId) {
  const messages = conversation.value?.messages ?? []
  if (!taskId || !messages.length) {
    return null
  }
  const ownerIndex = messages.findIndex(msg => messageTasks(msg).some(t => t?.id === taskId))
  if (ownerIndex < 0) {
    return null
  }
  const ownerMsg = messages[ownerIndex]
  if (ownerMsg.role === 'user') {
    return ownerMsg
  }
  if (ownerMsg.requestId) {
    const byReq = messages.find(
      msg => msg.role === 'user' && msg.requestId === ownerMsg.requestId
    )
    if (byReq) {
      return byReq
    }
  }
  for (let i = ownerIndex - 1; i >= 0; i--) {
    if (messages[i]?.role === 'user') {
      return messages[i]
    }
  }
  return ownerMsg
}

/** 点击右侧任务工作台顶部的任务标签：切换右侧任务并平滑定位到中间对话栏对应的提问卡片。 */
async function selectTaskFromWorkbench(task) {
  if (!task?.id) {
    return
  }
  selectTask(task)
  const targetMsg = findPromptMessageForTask(task.id)
  if (!targetMsg?.id) {
    return
  }
  await nextTick()
  const container = messageList.value
  const escapedId =
    typeof CSS !== 'undefined' && typeof CSS.escape === 'function'
      ? CSS.escape(String(targetMsg.id))
      : String(targetMsg.id).replace(/"/g, '\\"')
  const targetEl = container?.querySelector(`[data-message-id="${escapedId}"]`)
  if (targetEl) {
    targetEl.scrollIntoView({ behavior: 'smooth', block: 'start' })
    highlightedMessageId.value = ''
    await nextTick()
    highlightedMessageId.value = targetMsg.id
    window.clearTimeout(highlightTimer)
    highlightTimer = window.setTimeout(() => {
      if (highlightedMessageId.value === targetMsg.id) {
        highlightedMessageId.value = ''
      }
    }, 2200)
  }
}
function useStarter(text) {
  input.value = text.title+text.desc
  editor.value?.focus()
}
const candidates = computed(() =>
  agents.value.filter((item) =>
    item.name.toLowerCase().includes(query.value.toLowerCase())
  )
);
const generating = computed(() => conversation.value?.status === "running");
const canSend = computed(
  () =>
    // !busy.value &&
    !loading.value &&
    // !generating.value &&
    // input.value.trim() &&
    modelName.value
);
let timer
let controller
let streamController
let generation = 0
function stopPolling() {
  generation += 1
  window.clearTimeout(timer)
  controller?.abort()
  streamController?.abort()
}
function upsert(value) {
  if (!value?.id || value.archived || agentStore.historyTab === 'archived') {
    return;
  }
  const merged = [
    value,
    ...conversations.value.filter((item) => item.id !== value.id),
  ];
  merged.sort((a, b) => {
    const ta = new Date((a.updatedAtStr || a.updatedAt || '').replace(' ', 'T')).getTime() || 0;
    const tb = new Date((b.updatedAtStr || b.updatedAt || '').replace(' ', 'T')).getTime() || 0;
    return tb - ta;
  });
  conversations.value = merged;
}
function apply(value,type) {
  conversation.value = value
  window.sessionStorage.setItem('agentscope:lastConversation', value.id)
  if(type == 'open'){
    agentStore.setMainLoad(false)
    return
  }
  upsert(value)
}
async function scrollToEnd() {
  await nextTick();
  messageList.value?.scrollTo?.({
    top: messageList.value.scrollHeight,
    behavior: "smooth",
  });
}
function needsPolling(value) {
  if (value?.status === 'running') {
    return true
  }
  return (value?.messages ?? []).some(msg =>
    messageTasks(msg).some(t => ['running', 'queued'].includes(t?.status))
  )
}
async function refreshTaskBoard(id = conversation.value?.id) {
  if (!id) {
    taskBoard.value = null
    workspaceFiles.value = []
    return
  }
  try {
    const [boardRes, filesRes] = await Promise.allSettled([
      listConversationTasks(id),
      listConversationWorkspaceFiles(id)
    ])
    if (conversation.value?.id !== id) {
      return
    }
    if (boardRes.status === 'fulfilled' && boardRes.value) {
      taskBoard.value = boardRes.value
    }
    if (filesRes.status === 'fulfilled' && Array.isArray(filesRes.value)) {
      workspaceFiles.value = filesRes.value
    }
  } catch (e) {
    console.debug('刷新任务看板失败:', e)
  }
}
async function handleCancelTask(task) {
  const id = conversation.value?.id
  if (!id || !task?.id) {
    return
  }
  try {
    const updatedBoard = await cancelConversationTask(id, task.id)
    taskBoard.value = updatedBoard
    ElMessage.success(task.status === 'queued' ? '已取消排队任务' : '已停止运行中的子任务')
    await refresh()
  } catch (reason) {
    ElMessage.error(reason?.message || '取消任务失败')
  }
}
const shouldPoll = computed(() => {
  return conversation.value && needsPolling(conversation.value)
});
function schedule(type) {
  window.clearTimeout(timer)
  if (shouldPoll.value) {
    const current = generation
    timer = window.setTimeout(() => void refresh(current), 1500)
  }
}
async function refresh(current = generation) {
  const id = conversation.value?.id
  if (!id) {
    return
  }
  controller?.abort()
  const requestController = new AbortController()
  controller = requestController
  try {
    const value = await agentConversationById({id, signal:requestController.signal})
    if (current !== generation || conversation.value?.id !== id) {
      return
    }
    apply(value)
    void refreshTaskBoard(id)
    schedule()
    } catch (reason) {
      if (requestController.signal.aborted || current !== generation) {
        return
      }
      error.value = reason.message
      timer = window.setTimeout(() => void refresh(current), 3000)
    }
}

async function open(id) {
  stopPolling()
  const current = generation
  loading.value = true
  busy.value = false
  error.value = ''
  input.value = ''
  attachedImages.value = []
  selectedAgent.value = null
  selectedAgentId.value = null;
  pendingSend.value = null
  conversation.value = null
  selectedTaskId.value = ''
  taskBoard.value = null
  workspaceFiles.value = []
  activeToolLabel.value = ''
  try {
    const value = await agentConversationById({id})
    if (current !== generation) {
      return
    }
    apply(value,'open')
    void refreshTaskBoard(id)
    if (models.value.includes(value.modelName)) {
      modelName.value = value.modelName
    }
    await router.replace({ path: '/agentTask', query: { conversation: id } })
    schedule()
    void scrollToEnd()
  } catch (reason) {
    if (current === generation) {
      error.value = reason.message
    } 
    } finally {
      if (current === generation) {
        loading.value = false
      } 
  }
}
async function newConversation() {
  stopPolling()
  busy.value = false
  conversation.value = null
  selectedTaskId.value = ''
  taskBoard.value = null
  workspaceFiles.value = []
  activeToolLabel.value = ''
  input.value = ''
  attachedImages.value = []
  selectedAgent.value = null
  selectedAgentId.value = null;
  picker.value = false
  pendingSend.value = null
  error.value = ''
  isNewChat.value = false; 
  await router.replace({ path: '/agentTask' })
}
function resizeTextarea() {
  const textarea = editor.value
  if (!textarea) {
    return
  }
  // 
  textarea.style.height = 'auto'
  // 
  const newHeight = textarea.scrollHeight
  // 
  const minHeight = 60
  const maxHeight = 180

  // 应用高度
  if (newHeight < minHeight) {
    textarea.style.height = `${minHeight}px`
  } else if (newHeight > maxHeight) {
    textarea.style.height = `${maxHeight}px`
    textarea.style.overflowY = 'auto'
  } else {
    textarea.style.height = `${newHeight}px`
    textarea.style.overflowY = 'hidden'
  }
}
function onInput(event) {
  resizeTextarea()
  const caret = event.target.selectionStart
  const prefix = input.value.slice(0, caret)
  const match = prefix.match(/(?:^|\s)@([^@\s]*)$/)
  picker.value = Boolean(match) && !selectedAgent.value
  query.value = match?.[1] ?? ''
  mentionStart.value = match ? prefix.lastIndexOf('@') : -1
  mentionEnd.value = caret
}
function showPicker() {
  picker.value = !picker.value
  query.value = ''
  mentionStart.value = -1
}
function chooseAgent(agent) {
  selectedAgent.value = agent
  if (mentionStart.value >= 0) {
    input.value = input.value.slice(0, mentionStart.value) + input.value.slice(mentionEnd.value)
  }
  picker.value = false
  mentionStart.value = -1
  editor.value?.focus()
}
const handleAgentChange = (selectedId) => {
  const agent = candidates.value.find(item => item.id === selectedId);
  selectedAgent.value = agent
  if (mentionStart.value >= 0) {
    input.value = input.value.slice(0, mentionStart.value) + input.value.slice(mentionEnd.value)
  }
  picker.value = false
  mentionStart.value = -1
  editor.value?.focus()
};
const clearSelection = () => {
  selectedAgent.value = null;
  selectedAgentId.value = null;
};
const displayContent = (message) => {
  if (message.role !== 'assistant') {
    return null
  }
  if (!message.taskSessionId) {
    return message.content || null
  }
  const { task: t } = message
  if (t?.status === 'succeeded' && t.outputText && !t.currentStage) {
    return t.outputText
  }
  if (!t || (t?.status === 'succeeded' && !t.agentId)) {
    return message.content
  }
  return null
}
function retryTarget(message) {
  return conversation.value?.messages.find(item => item.requestId === message.requestId && item.role === 'user') || message
}
function onKeydown(event) {
  if (event.key === 'Escape') {
    picker.value = false
  }
  if (event.key === 'Enter' && !event.isComposing && (event.ctrlKey || event.metaKey) && canSend.value) {
    event.preventDefault()
    void send()
  }
}
async function send(retryMessage) {
  if(loading.value){
    return 
  }
  // Claw 模式：后台子任务轮询期间允许继续与主智能体对话；仅主智能体自身正在流式回复时点击按钮才触发停止
  if (busy.value || generating.value) {
    await stopChat();
    return;
  }
  if (!retryMessage && !canSend.value) {
    return
  }
  if (!retryMessage && !input.value.trim() && attachedImages.value.length === 0) {
    return
  }
  busy.value = true
  activeToolLabel.value = ''
  error.value = ''
  stopPolling()
  const current = generation
  try {
    if (!conversation.value) {
      const created = await agentCreate({modelName: modelName.value})
      if (current !== generation) {
        return
      }
      apply(created)
      await router.replace({ path: '/agentTask', query: { conversation: created.id } })
    }
    const body = retryMessage ? {
      requestId: retryMessage.requestId, content: retryMessage.content,
      agentId: retryMessage.agentId, modelName: retryMessage.modelName,
    }:{ 
      content: attachedImages.value.length > 0 ? "新会话" : input.value, 
      agentId: selectedAgent.value?.id ?? null, 
      modelName: modelName.value, 
      webSearchEnabled: selectedAgent.value?.id?false:isWebActive.value,
      ...(attachedImages.value.length > 0 && { filePath: fileImagePath.value }),
    }
    if (!retryMessage) {
      const previous = pendingSend.value
      body.requestId = previous && previous.content === body.content && previous.agentId === body.agentId && previous.modelName === body.modelName
        ? previous.requestId : uuidv4()
      pendingSend.value = { ...body }
    }
    const id = conversation.value.id
    streamController = new AbortController()
    const value = await agentSend(id, body, event => {
      if (current !== generation || conversation.value?.id !== id) {
        return
      }
      if (event.type === 'accepted') {
        apply(event.data)
        if (!retryMessage) {
          input.value = ''
          attachedImages.value = []
          selectedAgent.value = null
          selectedAgentId.value = null;
          picker.value = false
        }
      }
      if (event.type === 'tool_status' && event.data?.request_id === body.requestId) {
        activeToolLabel.value = event.data.status === 'running' ? (event.data.label || '正在调用工具') : ''
      }
      if (event.type === 'task_dispatched' && event.data?.request_id === body.requestId) {
        const d = event.data
        const messages = conversation.value?.messages ?? []
        let reply = messages.find(message => message.role === 'assistant' && message.requestId === body.requestId)
        if (reply) {
          if (!Array.isArray(reply.tasks)) {
            reply.tasks = []
          }
          if (!reply.tasks.some(t => t.id === d.task_id)) {
            reply.tasks.push({
              id: d.task_id,
              agentId: d.agent_id,
              title: d.title || '子智能体任务',
              status: d.status || 'running',
              currentStage: null,
              stageResults: [],
              events: []
            })
          }
        }
        void refreshTaskBoard(id)
        void scrollToEnd()
      }
      if (event.type === 'delta' && event.data.request_id === body.requestId) {
        const messages = conversation.value.messages
        let reply = messages.find(message => message.role === 'assistant' && message.requestId === body.requestId)
        if (!reply) {
          reply = { id: `stream-${body.requestId}`, role: 'assistant', content: '', requestId: body.requestId,
            agentId: null, taskSessionId: null, tasks: [], modelName: body.modelName, status: 'pending' }
          messages.push(reply)
          
          reply = messages.length > 0 ? messages[messages.length - 1] : undefined;
        }
        reply.content += event.data.text
        void scrollToEnd()
      }
    }, streamController.signal)
    if (current !== generation || conversation.value?.id !== id) {
      return
    }

    activeToolLabel.value = ''
    apply(value)
    void refreshTaskBoard(id)
      if (!retryMessage) {
        input.value = ''
        attachedImages.value = []
        selectedAgent.value = null
        picker.value = false
        pendingSend.value = null
        selectedAgentId.value = null;
      }
      schedule()
      void scrollToEnd()
  } catch (reason) {
      if (current === generation) {
        error.value = reason.message
        await refresh(current)
      }
  } finally {
        if (current === generation) {
          busy.value = false
          activeToolLabel.value = ''
        } 
  }
}
function getAgentWhiteList(){
  agentWhiteList().then(res=>{
    if(res.result.data.length){
      const result = (res.result.data || [])
        .find(item => item.hotMsgTypeCode === 'securities')
        ?.list?.slice(0, 6) || [];
          
        hotTopics.value = result;
    }
  })
  .catch(err => { 
    console.error('Failed to fetch:', err); 
  });
}
const processListToMap = (list) => {
  if (!Array.isArray(list)) {
    return {};
  } 
  
  return list.reduce((acc, { sortName, sortNo }) => {
    if (sortName && sortNo) {
    acc[sortName] = sortNo;
  }
    return acc;
  }, {});
};
function getSelectList(){
  let params = {
    topSorts: 'RISK_AGENT_TOOL_NAME,RISK_AGENT_STAGE_NAME' 
  }
  getSelectLists(params).then(res=>{
    toolNameMap.value = processListToMap(res.RISK_AGENT_TOOL_NAME);
    stageNameMap.value = processListToMap(res.RISK_AGENT_STAGE_NAME);
  })
}
async function stopChat(){
  const conversationId = conversation.value?.id;
  if (!conversationId) {
    console.warn('[StopChat] No active conversation ID found. Skipping API call.');
    return;
  }
  try{
    await agentStop(conversationId);
  }catch (error) {
    console.error('Failed to stop chat:', error);
  }
}
const toggleState = () => {
  isWebActive.value = !isWebActive.value;
};
const handleImageUpload = () => {
  if (busy.value || loading.value || generating.value) {
    return;
  }
  imageInputRef.value?.click();
};
//
async function loadPreviewUrl(filePath) {
  if (!filePath || previewUrlMap.value[filePath]) {
    return;
  }
  try {
    const res = await previewFile({ path: filePath });
    const previewData = res?.result || res;
    const dataUrl = previewData?.dataUrl || '';
    if (dataUrl) {
      previewUrlMap.value = { ...previewUrlMap.value, [filePath]: dataUrl };
    }
  } catch (err) {
    console.error('预览图片失败:', err);
  }
}
const onImageFileChange = async (event) => {
  const file = event.target.files?.[0];
  event.target.value = '';
  if (!file) {
    return;
  }
  if (!file.type.startsWith('image/')) {
    error.value = '请选择图片文件';
    return;
  }
  // 
  if (attachedImages.value.length >= 1) {
    error.value = '最多只能上传一张图片';
    return;
  }
  try {
    const formData = new FormData();
    formData.append('file', file);
    // 
    const uploadRes = await uploadImage(formData);
    const filePath = uploadRes?.result || uploadRes?.data?.result;
    if (!filePath) {
      fileImagePath.value = '';
      throw new Error('图片上传失败，未返回图片地址');
    }
    // 
    fileImagePath.value = filePath;
    const previewRes = await previewFile({ path: filePath });
    const previewData = previewRes?.result || previewRes;
    const dataUrl = previewData?.dataUrl;
    if (!dataUrl) {
      throw new Error('图片预览失败，未返回图片数据');
    }
    attachedImages.value = [dataUrl];
  } catch (err) {
    error.value = err.message || '图片上传失败';
  }
};
const removeAttachedImage = (index) => {
  attachedImages.value.splice(index, 1);
};
watch(
  () => conversation.value?.messages?.length,
  () => {
    conversation.value?.messages?.forEach(message => {
      if (message.role === 'user' && message.filePath && !previewUrlMap.value[message.filePath]) {
        void loadPreviewUrl(message.filePath);
      }
    });
  }
);
watch(
  () => route.query.conversation,
  async (id) => {
    if (route.path !== '/agentTask') {
      return; 
    }
    try {
      if (typeof id === "string" && id !== conversation.value?.id) {
        await open(id);
      } else if (!id && conversation.value) {
        await newConversation();
      }
    } catch (error) {
      console.error('加载错误:', error);
    } finally {
      
    }
  }
);
watch(
  conversations,
  (list) => {
    if (!conversation.value?.id || !Array.isArray(list)) {
      return;
    }
    const matched = list.find(item => item.id === conversation.value.id);
    if (matched && matched.title && matched.title !== conversation.value.title) {
      conversation.value = { ...conversation.value, title: matched.title };
    }
  }
);
watch(
  chatHistoryId, 
  (newId, oldId) => {
    if(newId){
      open(newId);
    }
  },
  { immediate: false } 
);
watch(
  isNewChat, 
  (newId, oldId) => {
    newConversation();
  },
  { immediate: false } 
);
onMounted(async () => {
  loading.value = true
  const current = generation
  getSelectList();
  getAgentWhiteList();
  const loaded = await Promise.allSettled([agentModel(), agentList()]);
  if (current !== generation) {
    return
  }
  if (loaded[0].status === 'fulfilled') {
    models.value = loaded[0].value.models
    modelName.value = loaded[0].value.defaultModel
  } else {
    error.value = loaded[0].reason.message
  }
  if (loaded[1].status === 'fulfilled') {
    agents.value = loaded[1].value.result
  }
    loading.value = false
  })
  onScopeDispose(() => {
    stopPolling()
    window.clearTimeout(highlightTimer)
  })

</script>

<style lang="scss" scoped>
.agent-task-container {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 100%;
  background-color: #f7f9fc;
  padding: 0px 24px 0px 24px;
}

.container-height1 {}
.container-height2{
  height: 92vh;
}
.agent-task-header { 
    display: flex; 
    justify-content: flex-start; 
    align-items: center; 
    height: 55px; 
    min-height: 55px; 
    border: 0; 
  }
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
  .agent-task-header h1 { 
      margin: 0; 
      font-size: 20px; 
      line-height: 1.4; 
      font-weight: 600; 
      background-image: linear-gradient(90deg, #5e7eff, #00a3e6, #4fc9c3);
      -webkit-background-clip: text;
      background-clip: text;
      color: transparent;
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
    min-height: 48px; 
    padding: 8px 24px; 
    border-bottom: 1px solid #e7eef9; 
    flex-shrink: 0; 
    }
  .chat-heading strong { 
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
    width: calc(100% - 86px);
    max-width: 1055px;
    margin: 0 auto 20px;
    padding: 16px;
    background: white;
    border: 1px solid #edf0f6;
    border-radius: 13px;
    box-shadow: 0 4px 14px #577caa0a;
    min-width: 580px;
  }

  .chat-composer.form textarea {
    width: 100%;
    min-height: 66px;
    max-height: 180px;
    padding: 0;
    border: 0;
    background: transparent;
    color: var(--ink);
    resize: none;
    font-size: 15px;
    line-height: 1.8;
  }

  .chat-composer.form textarea:focus {
    outline: none;
  }

  .chat-composer:focus-within {
    // border-color: #c9dcff;
  }

  .chat-composer textarea::placeholder {
    color: #8ea2c5;
  }

  .chat-main:not(.is-empty) .chat-composer {
    margin-top: 12px;
  }

  .chat-toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    margin-top: 14px;
  }
  .chat-agent-picker-wrapper{
    display: flex;
  }
  .chat-search-toggle{
    display: inline-flex;
    align-items: center;
    padding: 0px 20px 2px 15px;
    background-color: #ffffff;
    border: 1px solid #dcdfe6;
    border-radius: 8px;
    cursor: pointer;
    user-select: none;
    transition: all 0.3s ease;
    color: #8695B0;
    font-size: 14px;
    box-shadow: 0 2px 4px rgba(0, 0, 0, 0.05);
    outline: none;
    margin-left: 20px;
    white-space: nowrap;
    .icon-network {
      font-size: 16px;
      // line-height: 1;
      margin-right: 8px;
      display: inline-block;
      color: inherit; 
      // filter: grayscale(100%) brightness(0.6);
    }
  }
  .chat-search-toggle:hover {
    border-color: #1677ff; 
    color: #1677ff;
  }
  .chat-search-toggle.active {
    background-color: #e6f4ff;
    border-color: #1677ff;
    color: #1677ff;
    box-shadow: 0 0 0 2px rgba(22, 119, 255, 0.2);
  }
  .chat-search-toggle.active .icon-network {
    // filter: none;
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
    min-height: 60px;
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
    grid-template-columns: minmax(0, 1.05fr) minmax(420px, 0.95fr);
    gap: 16px;
  }
  .agent-task-layout.isPanelCollapse{
    gap: 0px;
    grid-template-columns: minmax(0, 1fr) 0px; 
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

  .chat-search-toggle {
    padding: 0 10px 2px 10px;
    margin-left: 8px;
  }
  .chat-search-toggle .label-text {
    display: none;
  }
  .chat-search-toggle .icon-network {
    margin-right: 0;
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
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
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
  border: 1px solid #d6e2f2;
  background: #ffffff;
  color: #365275;
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 6px;
  cursor: pointer;
  margin-left: 4px;
  transition: all 0.15s;

  &:hover {
    border-color: #3b7eff;
    color: #1d6fe2;
    background: #f5f9ff;
  }
}

.claw-stat-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;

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

  &.dot-running { background: #2678f3; }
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
