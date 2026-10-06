<script setup>
import { computed, ref } from 'vue'
import { sessionsApi } from '../../api/modules/sessions'
import StatusBadge from '../common/StatusBadge.vue'
import ErrorNotice from '../common/ErrorNotice.vue'
import HumanReviewPanel from './HumanReviewPanel.vue'
import RunProgressPanel from './RunProgressPanel.vue'
import StageResultsPanel from './StageResultsPanel.vue'
import { stageLabel, workflowErrorText } from '../../utils/display'
const props = defineProps({ task: { type: Object, required: true } })
const emit = defineEmits(['refresh'])
const busy = ref(false)
const error = ref('')
const reviewError = ref('')
const priorStages = computed(() => (props.task.stage_results ?? []).filter(item => item.stage_code !== 'report_generation'))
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
    <div class="panel-title"><strong>智能体分析</strong><StatusBadge :status="task.status" /></div>
    <p class="form-hint">{{ stageLabel(task.current_stage) }} · {{ task.model_name }}</p>
    <ErrorNotice :message="error || (task.last_run_error ? workflowErrorText(task.last_run_error) : '')" />
    <button v-if="task.status === 'failed'" type="button" :disabled="busy" @click="retry">重试分析任务</button>
    <HumanReviewPanel v-if="task.pending_interaction" :key="task.pending_interaction.id" :interaction="task.pending_interaction" :busy="busy" :validation-error="reviewError" @submit="respond" />
    <RunProgressPanel v-if="task.status === 'running'" :events="task.events ?? []" :running="true" :current-stage="task.current_stage" :final-texts="[task.output_text]" />
    <details v-if="priorStages.length"><summary>查看分析阶段</summary><StageResultsPanel :items="priorStages" :current-stage="task.current_stage" :running="task.status === 'running'" /></details>
  </section>
</template>
