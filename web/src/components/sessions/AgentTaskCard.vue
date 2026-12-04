<script setup>
import { computed, ref } from 'vue'
import { sessionsApi } from '../../api/modules/sessions'
import ErrorNotice from '../common/ErrorNotice.vue'
import HumanReviewPanel from './HumanReviewPanel.vue'
import RunProgressPanel from './RunProgressPanel.vue'
import StageResultsPanel from './StageResultsPanel.vue'
import { stageLabel, workflowErrorText } from '../../utils/display'
import UiIcon from '../common/UiIcon.vue'
const props = defineProps({ task: { type: Object, required: true } })
const emit = defineEmits(['refresh', 'select'])
const busy = ref(false)
const error = ref('')
const reviewError = ref('')
const priorStages = computed(() => (props.task.stage_results ?? []).filter(item => item.stage_code !== 'report_generation'
  && !(props.task.pending_interaction && item.stage_code === props.task.current_stage)))
async function retry() {
  busy.value = true
  error.value = ''
  try {
    await sessionsApi.retry(props.task.id)
    emit('refresh')
  }
  catch (reason) { error.value = reason.message }
  finally { busy.value = false }
}
async function respond(response) {
  busy.value = true
  reviewError.value = ''
  try {
    await sessionsApi.respond(props.task.id, props.task.pending_interaction.id, response)
    emit('refresh')
  }
  catch (reason) { reviewError.value = `审核提交失败：${reason.message}。已填写内容已保留。` }
  finally { busy.value = false }
}
</script>

<template>
  <section class="chat-task" aria-label="智能体分析任务">
    <button type="button" class="chat-task-current" @click="emit('select')"><span>当前阶段</span><strong>{{ task.stage_results?.find(item => item.stage_code === task.current_stage)?.stage_name || stageLabel(task.current_stage) }}</strong><span class="task-state" :class="task.status">{{ ({ waiting_human: '待确认', running: '分析中', succeeded: '已完成', failed: '执行失败' })[task.status] || task.status }}</span><UiIcon name="external" /></button>
    <StageResultsPanel v-if="priorStages.length" compact :items="priorStages" :current-stage="task.current_stage" :running="false" />
    <ErrorNotice :message="error || (task.last_run_error ? workflowErrorText(task.last_run_error) : '')" />
    <button v-if="task.status === 'failed'" type="button" :disabled="busy" @click="retry">重试分析任务</button>
    <section v-if="task.pending_interaction" class="chat-review-stage"><header>{{ stageLabel(task.current_stage) }}<span class="task-state waiting_human">待确认</span></header><HumanReviewPanel compact :key="task.pending_interaction.id" :interaction="task.pending_interaction" :busy="busy" :validation-error="reviewError" @submit="respond" /></section>
    <RunProgressPanel v-if="task.status === 'running'" :events="task.events ?? []" :running="true" :current-stage="task.current_stage" :final-texts="[task.output_text]" />
  </section>
</template>
