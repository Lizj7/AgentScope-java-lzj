<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import ErrorNotice from '@/components/common/ErrorNotice.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { agentsViewListApi, agentsViewCreateApi, agentsViewUpdateApi, skillsListApi,findRoleList } from '@/apis/agentsView'
import { mcpServersListApi } from '@/apis/mcpServers/index.js'

const blank = () => ({
  name: '', description: '', systemPrompt: '', modelName: '', temperature: null,
  maxIterations: 10, orchestratorId: '', capabilityIds: {}, mcpIds: [],roleNo:''
})
const form = reactive(blank())
const items = ref([])
const skills = ref([])
const servers = ref([])
const editingId = ref(null)
const busy = ref(false)
const error = ref('')
const panelSelect = ref('')
const filterOptions = ref([])
// 选中分组后筛选列表
function onPanelSelectChange(value) {
  agentsViewListApi({roleNo: value}).then((res) => {
    items.value = res.result || []
  })
}
function latestPublishedVersion(skill) {
  return skill.versions.find((version) => version.id === skill.latestVersionId)
    ?? [...skill.versions].reverse().find((version) => version.status === 'published')
    ?? skill.versions.at(-1)
    ?? null
}
function versionsFor(skill, role) {
  const latest = latestPublishedVersion(skill)
  const boundId = editingId.value
    ? items.value.find((item) => item.id === editingId.value)?.bindings
      .find((binding) => binding.skillId === skill.id && binding.bindingRole === role)?.skillVersionId
    : undefined
  const bound = skill.versions.find((version) => version.id === boundId)
  return [latest, bound].filter((value, index, all) => Boolean(value) && all.findIndex((candidate) => candidate?.id === value?.id) === index)
}
const orchestrators = computed(() => skills.value.filter((skill) => skill.skillType === 'orchestrator'))
const capabilities = computed(() => skills.value.filter((skill) => skill.skillType === 'capability'))
const orchestratorOptions = computed(() => orchestrators.value.flatMap((skill) => versionsFor(skill, 'orchestrator').map((version) => ({ skill, version }))))
const selectedVersionIds = computed(() => [
  form.orchestratorId,
  ...Object.values(form.capabilityIds),
].filter(Boolean))
const requiredMcpIds = computed(() => {
  const selectedSkills = skills.value.filter((skill) => skill.versions.some((version) => selectedVersionIds.value.includes(version.id)))
  return [...new Set(selectedSkills.flatMap((skill) => skill.mcpRequirements.filter((item) => item.required).map((item) => item.mcpServerId)))]
})
watch(requiredMcpIds, (ids) => {
  form.mcpIds = [...new Set([...form.mcpIds, ...ids])]
})
function getRoleList(){
  findRoleList()
  .then(res => {
      filterOptions.value = Object.entries(res.result).map(([key, value]) => ({
        label: value,
        value: key,
      }))
  })
  .catch(err => {
      console.error('失败:', err)
  })
}
async function load() {
  getRoleList()
  const [agents, nextSkills, nextServers] = await Promise.all([
    agentsViewListApi(), skillsListApi(), mcpServersListApi(),
  ])
  items.value = agents.result||[];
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
  const bindings = item.bindings || []
  const orchestrator = bindings.find((binding) => binding.bindingRole === 'orchestrator')
  const capabilityIds = {}
  for (const binding of bindings.filter((value) => value.bindingRole === 'capability')) {
    capabilityIds[binding.skillId] = binding.skillVersionId
  }
  Object.assign(form, {
    name: item.name,
    description: item.description,
    systemPrompt: item.systemPrompt,
    modelName: item.modelName,
    temperature: item.temperature,
    maxIterations: item.maxIterations,
    orchestratorId: orchestrator?.skillVersionId ?? '',
    capabilityIds,
    mcpIds: (item.mcpBindings || []).filter((binding) => binding.enabled).map((binding) => binding.mcpServerId),
    roleNo:form.roleNo
  })
  error.value = ''
  window.scrollTo({ top: 0, behavior: 'smooth' })
}
function toggleCapability(skill, enabled) {
  if (!enabled) {
delete form.capabilityIds[skill.id]
} else {
form.capabilityIds[skill.id] = versionsFor(skill, 'capability')[0]?.id ?? ''
}
}
function toggleMcp(id, enabled) {
  if (!enabled && requiredMcpIds.value.includes(id)) {
return
}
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
    name: form.name.trim(), description: form.description.trim(), systemPrompt: form.systemPrompt,
    modelName: form.modelName.trim(), temperature: form.temperature,
    maxIterations: form.maxIterations,
    orchestratorSkillVersionId: form.orchestratorId,
    capabilitySkillVersionIds: Object.values(form.capabilityIds).filter(Boolean),
    mcpServerIds: [...new Set([...form.mcpIds, ...requiredMcpIds.value])],
    roleNo:form.roleNo
  }
  try {
    if (editingId.value) {
      await agentsViewUpdateApi(editingId.value, body)
    } else {
      await agentsViewCreateApi(body)
    }
    await load()
    reset()
  } catch (reason) {
    error.value = reason.message
  } finally {
    busy.value = false
  }
}
onMounted(() => load().catch((reason) => {
 error.value = reason.message; 
}))
</script>

<template>
  <div class="agents-view-container">
    <header class="agents-view-header">
      <img
        class="agents-view-img"
        src="@/assets/images/modules/agent/task.png"
        alt=""
      />
      <span class=""></span><h1>智能体编排</h1>
    </header>
    <div class="agent-layout">
      <form class="panel form" @submit.prevent="save">
        <div class="editor-actions"><h3>{{ editingId ? '编辑智能体' : '创建智能体' }}</h3><button v-if="editingId" type="button" class="secondary" @click="reset">取消编辑</button></div>
        <label>名称<input v-model="form.name" required maxlength="128" /></label>
        <label>描述<textarea v-model="form.description" rows="2" maxlength="500" /></label>
        <label>系统提示词<textarea v-model="form.systemPrompt" rows="5" required /></label>
        <div class="form-grid two"><label>模型<input v-model="form.modelName" placeholder="留空使用服务端默认模型，或填写网关中的模型名称" /></label><label>最大迭代<input v-model.number="form.maxIterations" type="number" min="1" max="100" required /></label></div>
        <label>Temperature（留空使用模型默认）<input v-model.number="form.temperature" type="number" min="0" max="2" step="0.1" /></label>
        <fieldset class="choice-fieldset">
          <legend><b>主控 SKILL</b><span>必须且只能选择一个</span></legend>
          <div v-if="!orchestratorOptions.length" class="type-empty">暂无已发布的主控 SKILL</div>
          <label v-else>主控流程版本<select v-model="form.orchestratorId" required><option value="">请选择</option><option v-for="option in orchestratorOptions" :key="option.version.id" :value="option.version.id">{{ option.skill.displayName }} · v{{ option.version.versionNo }} · {{ option.version.status }}</option></select></label>
        </fieldset>
        <fieldset class="choice-fieldset">
<legend><b>能力 SKILL</b><span>每项最多选择一个版本</span></legend>
          <div class="capability-grid">
            <article v-for="skill in capabilities" :key="skill.id" class="capability-choice" :class="{ selected: Boolean(form.capabilityIds[skill.id]) }">
              <label class="check"><input type="checkbox" :checked="Boolean(form.capabilityIds[skill.id])" @change="toggleCapability(skill, $event.target.checked)" />{{ skill.displayName }}</label>
              <select v-if="form.capabilityIds[skill.id]" v-model="form.capabilityIds[skill.id]">
                <option v-for="version in versionsFor(skill, 'capability')" :key="version.id" :value="version.id">v{{ version.versionNo }} · {{ version.status }}</option>
              </select>
            </article>
          </div>
        </fieldset>
        <fieldset>
<legend>MCP 工具权限</legend>
          <label v-for="server in servers" :key="server.id" class="check"><input type="checkbox" :checked="form.mcpIds.includes(server.id)" :disabled="requiredMcpIds.includes(server.id)" @change="toggleMcp(server.id, $event.target.checked)" />{{ server.displayName }}<small v-if="requiredMcpIds.includes(server.id)">SKILL 必需</small></label>
        </fieldset>
        <fieldset>
          <legend>分组</legend>
          <el-select v-model="form.roleNo" placeholder="请选择分组" clearable style="width: 100%">
            <el-option v-for="item in filterOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </fieldset>
        <ErrorNotice :message="error" />
        <button :disabled="busy">{{ busy ? '保存中…' : editingId ? '保存智能体' : '创建智能体' }}</button>
      </form>
      <section class="panel list">
        <div class="panel-title">
          <div class="panel-title-left">
          <h3>智能体列表</h3>
          <el-select v-model="panelSelect" placeholder="请选择分组" clearable class="panel-select" @change="onPanelSelectChange">
            <el-option v-for="item in filterOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          </div>
          <span>{{ items.length }} 项</span>
        </div>
        <div v-if="!items.length" class="empty">尚未创建智能体。</div>
        <button v-for="item in items" :key="item.id" type="button" class="row row-button" :class="{ selected: editingId === item.id }" @click="edit(item)">
          <div><strong>{{ item.name }}</strong><p>{{ item.description || item.systemPrompt }}</p><div class="chips"><span v-for="binding in (item.bindings || [])" :key="binding.id" :class="`skill-role ${binding.bindingRole}`">{{ binding.skillDisplayName }} · v{{ binding.versionNo }}</span></div></div>
          <StatusBadge :status="item.status" />
        </button>
      </section>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.agents-view-container {
  display: flex;
  flex-direction: column;
  min-height: 100%;
  background-color: #f7f9fc;
  padding: 0px 24px 24px 24px;
  box-sizing: border-box;
}
.agents-view-header { 
    display: flex; 
    justify-content: flex-start; 
    align-items: center; 
    gap: 14px; 
    height: 55px; 
    min-height: 55px; 
    border: 0; 
  }
  .agents-view-img { 
    display: grid; 
    place-items: center; 
    border-radius: 8px; 
    margin-right: 12px;
  }
  .agents-view-header h1 { 
      margin: 0; 
      font-size: 20px; 
      line-height: 1.4; 
      font-weight: 600; 
      background-image: linear-gradient(90deg, #5e7eff, #00a3e6, #4fc9c3);
      -webkit-background-clip: text;
      background-clip: text;
      color: transparent;
  }
.agent-layout { display: grid; grid-template-columns: 580px minmax(0, 1fr); gap: 20px; align-items: start; }
.agent-layout {
  grid-template-columns: minmax(360px, 520px) minmax(0, 1fr);
}
@media (max-width: 1100px) {
  .agent-layout {
    grid-template-columns: minmax(0, 1fr);
  }
}
@media (max-width: 767px) {
  .agent-layout {
    grid-template-columns: minmax(0, 1fr);
  }
}
.panel { background: #fbfdff; border: 1px solid #e0ebfa; border-radius: 13px; }
.panel { padding: 26px; }
.panel-title { display: flex; align-items: center; justify-content: space-between; padding-bottom: 16px; border-bottom: 1px solid #e5edf8; }
.panel-select{ width: 125px; margin-left: 20px;}
.panel-title-left{ display: flex; align-items: center; justify-content: space-between; }
.panel-title h3 { margin: 0; font-size: 16px; }
.panel-title span { color: #8a9ab1; font-size: 11px; }.form { display: flex; flex-direction: column; gap: 16px; }
.form label { display: flex; flex-direction: column; gap: 7px; color: #65786f; font-size: 12px; }
.form input, .form textarea, .form select, .human-review input, .human-review textarea, .human-review select { width: 100%; padding: 10px 12px; color: #34465e; background: #ffffff; border: 1px solid #ccdcf2; border-radius: 8px; resize: vertical; }
.form button, .retry-button { padding: 11px 14px; color: #fff; background: #329bc6; border: 0; border-radius: 8px; font-weight: 600; cursor: pointer; }
.form button:hover, .retry-button:hover { background: #2687b3; }
.form button.secondary { color: #329bc6; background: #edf5fc; }
.form button.secondary:hover { background: #dfedfb; }
.form-grid.two { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.editor-actions { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.editor-actions h3 { margin: 3px 0 0; }
.editor-actions > button { width: auto; padding: 8px 12px; }
.choice-fieldset legend { display: flex; align-items: center; gap: 8px; }
.choice-fieldset legend span { color: #819189; font-size: 9px; }
.type-empty { padding: 18px 10px; color: #82928c; background: #f0f3ee; border-radius: 8px; text-align: center; font-size: 10px; }
.capability-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.capability-choice { padding: 10px; background: #ffffff; border: 1px solid #d8e0da; border-radius: 8px; }
.capability-choice.selected { background: #edf4ee; border-color: #6e9a82; }
.capability-choice select { width: 100%; margin-top: 6px; padding: 7px; border: 1px solid #ccd6cf; border-radius: 6px; }
.form label.check { display: flex; flex-direction: row; align-items: center; gap: 8px; padding: 5px; }
.check input { width: auto !important; }
.check small { margin-left: auto; color: #329bc6; }
.empty { padding: 65px 20px; color: #84948e; text-align: center; }
.empty.compact { padding: 32px 10px; }
.row { display: flex; align-items: flex-start; justify-content: space-between; gap: 24px; padding: 20px 3px; border-bottom: 1px solid #e6edf8; }
.row strong { font-family: "PingFang SC", "Microsoft YaHei", sans-serif; font-size: 16px; }
.row code { margin-left: 10px; color: #8b9a94; font-size: 10px; }
.row p { max-width: 650px; margin: 8px 0 0; color: #8a9ab1; font-size: 12px; line-height: 1.55; }
.row-actions { display: flex; flex-direction: column; align-items: flex-end; gap: 8px; white-space: nowrap; }
.row-actions button { padding: 6px 9px; color: #547ba5; background: #ffffff; border: 1px solid #ccdcf2; border-radius: 7px; cursor: pointer; font-size: 10px; }
.row-button { width: 100%; color: inherit; background: transparent; border: 0; text-align: left; cursor: pointer; }
.row-button:hover, .row-button.selected { background: #f0f7ff; }
.chips { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 10px; }
.chips span { padding: 4px 8px; color: #587aa5; border: 1px solid #c8dcf8; border-radius: 20px; font-size: 9px; }
.chips .orchestrator { color: #fff; background: #329bc6; border-color: #329bc6; }
legend { padding: 0 7px; color: #65786f; font-size: 12px; }
fieldset { padding: 12px; border: 1px solid #e0ebfa; border-radius: 8px; }
</style>
