<script setup>
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import {
sessionsRetryApi,
sessionsRespondApi
} from "@/apis/sessionsView";
import ErrorNotice from '../common/ErrorNotice.vue'
import HumanReviewPanel from './HumanReviewPanel.vue'
import RunProgressPanel from './RunProgressPanel.vue'
import StageResultsPanel from './StageResultsPanel.vue'
import { stageLabel, workflowErrorText } from '@/utils/display'
import UiIcon from '../common/UiIcon.vue'
const props = defineProps({ 
    task: { 
      type: Object, 
      required: true 
    },  
    toolNameMap: {
      type: Object,
      default: () => ({})
    },
    stageNameMap: {
      type: Object,
      default: () => ({})
    } 
})


const emit = defineEmits(['refresh', 'select'])
const busy = ref(false)
const error = ref('')
const reviewError = ref('')
const MAX_RETRY = 3;
const retryCountMap = new Map();

const priorStages = computed(() => (props.task.stageResults ?? []).filter(item => item.stageCode !== 'report_generation'
  && !(props.task.pendingInteraction && item.stageCode === props.task.currentStage)))
const currentCount = computed(() => {
  const id = props.task?.id;
  if (!id) {
    return 0;
  }
  return retryCountMap.get(id) || 0;
});

const isLimitReached = computed(() => {
  return currentCount.value >= MAX_RETRY;
});

async function retry() {
  const id = props.task?.id;
  if (!id || isLimitReached.value) {
    return;
  }

  busy.value = true
  error.value = ''
  const newCount = currentCount.value + 1;
  retryCountMap.set(id, newCount);

  try {
    await sessionsRetryApi(props.task.id)
    emit('refresh')
  } catch (reason) {
    error.value = reason.message 
  } finally {
    busy.value = false 
  }
}

const handleReset = async() => {
  const id = props.task?.id;
  if (!id) {
    return;
  }
  retryCountMap.set(id, 0);

  busy.value = true;
  error.value = '';
  
  try {
    console.log('重置后正在发起重试...');
    await sessionsRetryApi(id);
    emit('refresh');
  } catch (reason) {
    error.value = reason.message;
  } finally {
    busy.value = false;
  }
};
async function respond(response) {
  busy.value = true
  reviewError.value = ''
  try {
    await sessionsRespondApi({sessionId:props.task.id,interactionId:props.task.pendingInteraction.id,response })
    emit('refresh')
  } catch (reason) {
 reviewError.value = `审核提交失败：${reason.message}。已填写内容已保留。` 
} finally {
 busy.value = false 
}
}

watch(
  () => props.task?.status, 
  (newStatus, oldStatus) => {
    if (newStatus === 'failed') {
      retry()
    }
  },
  { immediate: true } 
);

onBeforeUnmount(() => {
  if (props.task?.id) {
    retryCountMap.delete(props.task.id);
  }
});

</script>

<template>
  <section class="chat-task" aria-label="智能体分析任务">
    <!-- <button type="button" class="chat-task-current" @click="emit('select')">
      <span>当前阶段</span>
      <strong>{{
        task.stageResults?.find(
          (item) => item.stageCode === task.currentStage
        )?.stageName || stageLabel(task.currentStage)
      }}</strong
      ><span class="task-state" :class="task.status">{{
        {
          waiting_human: "待确认",
          running: "分析中",
          succeeded: "已完成",
          failed: "执行失败",
        }[task.status] || task.status
      }}</span
      ><UiIcon name="external" />
    </button> -->
    <StageResultsPanel
      v-if="priorStages.length"
      compact
      :items="priorStages"
      :current-stage="task.currentStage"
      :running="false"
      :stage-name-map="stageNameMap"
    />
    <ErrorNotice
      :message="
        error ||
        (task.lastRunError ? workflowErrorText(task.lastRunError) : '')
      "
    />
    <button
      v-if="task.status === 'failed'&&isLimitReached"
      type="button"
      :disabled="busy"
      class="retryBtn"
      @click="handleReset"
    >
      <img
        src="@/assets/images/modules/agent/reTry.svg"
        alt=""
      />
      重试分析任务
    </button>
    <section v-if="task.pendingInteraction" class="chat-review-stage">
      <header>
        {{ stageLabel(task.currentStage)
        }}<span class="task-state waiting_human">待确认</span>
      </header>
      <HumanReviewPanel
        :key="task.pendingInteraction.id"
        compact
        :interaction="task.pendingInteraction"
        :busy="busy"
        :validation-error="reviewError"
        @submit="respond"
      />
    </section>
    <RunProgressPanel

      :events="task.events ?? []"
      :running="task.status === 'running'"
      :current-stage="task.currentStage"
      :final-texts="[task.outputText]"
      :tool-name-map="toolNameMap"
      :stage-name-map="stageNameMap"
    />
  </section>
</template>
