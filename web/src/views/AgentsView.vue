<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import AppShell from '../layouts/AppShell.vue'
import ErrorNotice from '../components/common/ErrorNotice.vue'
import StatusBadge from '../components/common/StatusBadge.vue'
import { agentsApi } from '../api/modules/agents'
import { mcpServersApi } from '../api/modules/mcp-servers'
import { skillsApi } from '../api/modules/skills'
import { latestPublishedVersion } from '../utils/display'
const blank = () => ({
  name: '', description: '', systemPrompt: '', modelName: '', temperature: null,
  maxIterations: 10, orchestratorId: '', capabilityIds: {}, mcpIds: [],
})
const form = reactive(blank())
const items = ref([])
const skills = ref([])
const servers = ref([])
const editingId = ref(null)
const busy = ref(false)
const error = ref('')
function versionsFor(skill, role) {
  const latest = latestPublishedVersion(skill)
  const boundId = editingId.value
    ? items.value.find((item) => item.id === editingId.value)?.bindings
      .find((binding) => binding.skill_id === skill.id && binding.binding_role === role)?.skill_version_id
    : undefined
  const bound = skill.versions.find((version) => version.id === boundId)
  return [latest, bound].filter((value, index, all) => Boolean(value) && all.findIndex((candidate) => candidate?.id === value?.id) === index)
}
const orchestrators = computed(() => skills.value.filter((skill) => skill.skill_type === 'orchestrator'))
const capabilities = computed(() => skills.value.filter((skill) => skill.skill_type === 'capability'))
const orchestratorOptions = computed(() => orchestrators.value.flatMap((skill) => versionsFor(skill, 'orchestrator').map((version) => ({ skill, version }))))
const selectedVersionIds = computed(() => [
  form.orchestratorId,
  ...Object.values(form.capabilityIds),
].filter(Boolean))
const requiredMcpIds = computed(() => {
  const selectedSkills = skills.value.filter((skill) => skill.versions.some((version) => selectedVersionIds.value.includes(version.id)))
  return [...new Set(selectedSkills.flatMap((skill) => skill.mcp_requirements.filter((item) => item.required).map((item) => item.mcp_server_id)))]
})
watch(requiredMcpIds, (ids) => {
  form.mcpIds = [...new Set([...form.mcpIds, ...ids])]
})
async function load() {
  const [agents, nextSkills, nextServers] = await Promise.all([
    agentsApi.list(), skillsApi.list(), mcpServersApi.list(),
  ])
  items.value = agents
  skills.value = nextSkills
  servers.value = nextServers
}
function reset() {
  Object.assign(form, blank())
  editingId.value = null
  error.value = ''
}
function edit(item) {
  editingId.value = item.id
  const orchestrator = item.bindings.find((binding) => binding.binding_role === 'orchestrator')
  const capabilityIds = {}
  for (const binding of item.bindings.filter((value) => value.binding_role === 'capability')) {
    capabilityIds[binding.skill_id] = binding.skill_version_id
  }
  Object.assign(form, {
    name: item.name,
    description: item.description,
    systemPrompt: item.system_prompt,
    modelName: item.model_name,
    temperature: item.temperature,
    maxIterations: item.max_iterations,
    orchestratorId: orchestrator?.skill_version_id ?? '',
    capabilityIds,
    mcpIds: item.mcp_bindings.filter((binding) => binding.enabled).map((binding) => binding.mcp_server_id),
  })
  error.value = ''
  window.scrollTo({ top: 0, behavior: 'smooth' })
}
function toggleCapability(skill, enabled) {
  if (!enabled)
    delete form.capabilityIds[skill.id]
  else
    form.capabilityIds[skill.id] = versionsFor(skill, 'capability')[0]?.id ?? ''
}
function toggleMcp(id, enabled) {
  if (!enabled && requiredMcpIds.value.includes(id))
    return
  form.mcpIds = enabled ? [...new Set([...form.mcpIds, id])] : form.mcpIds.filter((value) => value !== id)
}
async function save() {
  error.value = ''
  if (!form.orchestratorId) {
    error.value = '请选择一个主控流程版本'
    return
  }
  busy.value = true
  const body = {
    name: form.name.trim(), description: form.description.trim(), system_prompt: form.systemPrompt,
    model_name: form.modelName.trim(), temperature: form.temperature,
    max_iterations: form.maxIterations,
    orchestrator_skill_version_id: form.orchestratorId,
    capability_skill_version_ids: Object.values(form.capabilityIds).filter(Boolean),
    mcp_server_ids: [...new Set([...form.mcpIds, ...requiredMcpIds.value])],
  }
  try {
    if (editingId.value)
      await agentsApi.update(editingId.value, body)
    else
      await agentsApi.create(body)
    await load()
    reset()
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
onMounted(() => void load().catch((reason) => { error.value = reason.message; }))
</script>

<template>
  <AppShell title="智能体编排" eyebrow="AGENT COMPOSITION">
    <div class="agent-layout">
      <form class="panel form" @submit.prevent="save">
        <div class="editor-actions"><h3>{{ editingId ? '编辑智能体' : '创建智能体' }}</h3><button v-if="editingId" type="button" class="secondary" @click="reset">取消编辑</button></div>
        <label>名称<input v-model="form.name" required maxlength="128" /></label>
        <label>描述<textarea v-model="form.description" rows="2" maxlength="500" /></label>
        <label>系统提示词<textarea v-model="form.systemPrompt" rows="5" required /></label>
        <div class="form-grid two"><label>模型<input v-model="form.modelName" placeholder="留空使用服务端默认模型，或填写网关中的模型名称" /></label><label>最大迭代<input v-model.number="form.maxIterations" type="number" min="1" max="100" required /></label></div>
        <label>Temperature（留空使用模型默认）<input v-model.number="form.temperature" type="number" min="0" max="2" step="0.1" /></label>
        <fieldset class="choice-fieldset"><legend><b>主控 SKILL</b><span>必须且只能选择一个</span></legend>
          <div v-if="!orchestratorOptions.length" class="type-empty">暂无已发布的主控 SKILL</div>
          <label v-else>主控流程版本<select v-model="form.orchestratorId" required><option value="">请选择</option><option v-for="option in orchestratorOptions" :key="option.version.id" :value="option.version.id">{{ option.skill.display_name }} · v{{ option.version.version_no }} · {{ option.version.status }}</option></select></label>
        </fieldset>
        <fieldset class="choice-fieldset"><legend><b>能力 SKILL</b><span>每项最多选择一个版本</span></legend>
          <div class="capability-grid">
            <article v-for="skill in capabilities" :key="skill.id" class="capability-choice" :class="{ selected: Boolean(form.capabilityIds[skill.id]) }">
              <label class="check"><input type="checkbox" :checked="Boolean(form.capabilityIds[skill.id])" @change="toggleCapability(skill, $event.target.checked)" />{{ skill.display_name }}</label>
              <select v-if="form.capabilityIds[skill.id]" v-model="form.capabilityIds[skill.id]">
                <option v-for="version in versionsFor(skill, 'capability')" :key="version.id" :value="version.id">v{{ version.version_no }} · {{ version.status }}</option>
              </select>
            </article>
          </div>
        </fieldset>
        <fieldset><legend>MCP 工具权限</legend>
          <label v-for="server in servers" :key="server.id" class="check"><input type="checkbox" :checked="form.mcpIds.includes(server.id)" :disabled="requiredMcpIds.includes(server.id)" @change="toggleMcp(server.id, $event.target.checked)" />{{ server.display_name }}<small v-if="requiredMcpIds.includes(server.id)">SKILL 必需</small></label>
        </fieldset>
        <ErrorNotice :message="error" />
        <button :disabled="busy">{{ busy ? '保存中…' : editingId ? '保存智能体' : '创建智能体' }}</button>
      </form>
      <section class="panel list">
        <div class="panel-title"><h3>智能体列表</h3><span>{{ items.length }} 项</span></div>
        <div v-if="!items.length" class="empty">尚未创建智能体。</div>
        <button v-for="item in items" :key="item.id" type="button" class="row row-button" :class="{ selected: editingId === item.id }" @click="edit(item)">
          <div><strong>{{ item.name }}</strong><p>{{ item.description || item.system_prompt }}</p><div class="chips"><span v-for="binding in item.bindings" :key="binding.id" :class="`skill-role ${binding.binding_role}`">{{ binding.skill_display_name }} · v{{ binding.version_no }}</span></div></div>
          <StatusBadge :status="item.status" />
        </button>
      </section>
    </div>
  </AppShell>
</template>
