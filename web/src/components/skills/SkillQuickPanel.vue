<script setup>
import { computed, reactive, ref, watch } from 'vue'
import ErrorNotice from '../common/ErrorNotice.vue'
import { skillsApi } from '../../api/modules/skills'
import { formatTime, latestPublishedVersion } from '../../utils/display'
const props = defineProps({ skills: { type: Array, required: true }, servers: { type: Array, required: true }, selectedId: { type: [String, null], required: true } })
const emit = defineEmits(['update:selectedId', 'changed'])
const selectedVersionId = ref(null)
const markdown = ref('')
const changeNote = ref('')
const selectedMcpIds = ref([])
const busy = ref(false)
const error = ref('')
const deleteTarget = ref(null)
const createForm = reactive({
  name: '', displayName: '', description: '', skillType: 'capability', instructions: '',
  mcpIds: [],
})
const selected = computed(() => props.skills.find((skill) => skill.id === props.selectedId) ?? null)
const selectedVersion = computed(() => selected.value?.versions.find((version) => version.id === selectedVersionId.value)
  ?? (selected.value ? latestPublishedVersion(selected.value) : null))
watch(selected, (skill) => {
  const version = skill ? latestPublishedVersion(skill) : null
  selectedVersionId.value = version?.id ?? null
  markdown.value = version?.markdown ?? ''
  selectedMcpIds.value = skill?.mcp_requirements.map((item) => item.mcp_server_id) ?? []
  changeNote.value = ''
  error.value = ''
  deleteTarget.value = null
}, { immediate: true })
function chooseVersion(id) {
  selectedVersionId.value = id
  markdown.value = selected.value?.versions.find((version) => version.id === id)?.markdown ?? ''
  changeNote.value = ''
}
function toggleMcp(collection, id, checked) {
  const next = checked ? [...new Set([...collection, id])] : collection.filter((value) => value !== id)
  return next
}
async function create() {
  busy.value = true
  error.value = ''
  const content = `---\nname: ${createForm.name}\ndescription: ${createForm.description}\n---\n\n${createForm.instructions}`
  try {
    const skill = await skillsApi.create({
      name: createForm.name, display_name: createForm.displayName,
      description: createForm.description, skill_type: createForm.skillType,
      markdown: content, publish: true, mcp_server_ids: createForm.mcpIds,
    })
    Object.assign(createForm, { name: '', displayName: '', description: '', skillType: 'capability', instructions: '', mcpIds: [] })
    emit('update:selectedId', skill.id)
    emit('changed', skill.id)
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
async function importVersion(event) {
  const input = event.target
  const file = input.files?.[0]
  if (!selected.value || !file)
    return
  busy.value = true
  error.value = ''
  try {
    if (file.size > 120 * 1024 * 1024)
      throw new Error('ZIP 文件超过 120 MB')
    await skillsApi.importVersion(selected.value.id, file)
    emit('changed', selected.value.id)
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
    input.value = ''
  }
}
async function downloadPackage() {
  if (!selected.value || !selectedVersion.value)
    return
  busy.value = true
  error.value = ''
  try {
    await skillsApi.downloadPackage(selected.value.id, selectedVersion.value.id, `${selected.value.name}-v${selectedVersion.value.version_no}.zip`)
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
async function downloadAsset(id, path) {
  if (!selected.value || !selectedVersion.value)
    return
  busy.value = true
  error.value = ''
  try {
    await skillsApi.downloadAsset(selected.value.id, selectedVersion.value.id, id, path.split('/').pop())
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
function askDelete(kind) {
  if (!selected.value || busy.value)
    return
  deleteTarget.value = kind === 'skill'
    ? { kind, skillId: selected.value.id, label: selected.value.display_name }
    : { kind, skillId: selected.value.id, versionId: selectedVersion.value.id, label: `v${selectedVersion.value.version_no}` }
  error.value = ''
}
async function confirmDelete() {
  const target = deleteTarget.value
  if (!target || busy.value)
    return
  busy.value = true
  error.value = ''
  try {
    if (target.kind === 'skill') {
      await skillsApi.delete(target.skillId)
      emit('update:selectedId', null)
      emit('changed', null)
    }
    else {
      await skillsApi.deleteVersion(target.skillId, target.versionId)
      emit('changed', target.skillId)
    }
    deleteTarget.value = null
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
async function publishVersion() {
  if (!selected.value)
    return
  busy.value = true
  error.value = ''
  try {
    await skillsApi.createVersion(selected.value.id, {
      markdown: markdown.value, change_note: changeNote.value, publish: true,
      mcp_server_ids: selectedMcpIds.value,
    })
    emit('changed', selected.value.id)
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="split">
    <form v-if="!selected" class="panel form" @submit.prevent="create">
      <h3>快速创建 SKILL</h3>
      <label>标识<input v-model="createForm.name" required pattern="[a-z0-9][a-z0-9_-]*" /></label>
      <label>显示名称<input v-model="createForm.displayName" required maxlength="160" /></label>
      <label>描述<textarea v-model="createForm.description" required rows="3" maxlength="2000" /></label>
      <label>类型<select v-model="createForm.skillType"><option value="orchestrator">主控流程</option><option value="capability">能力模块</option></select></label>
      <label>执行说明<textarea v-model="createForm.instructions" required rows="13" placeholder="说明何时使用、执行步骤和输出要求" /></label>
      <fieldset><legend>依赖的 MCP</legend><label v-for="server in servers" :key="server.id" class="check"><input type="checkbox" :checked="createForm.mcpIds.includes(server.id)" @change="createForm.mcpIds = toggleMcp(createForm.mcpIds, server.id, $event.target.checked)" />{{ server.display_name }}</label></fieldset>
      <ErrorNotice :message="error" />
      <button :disabled="busy">{{ busy ? '创建中…' : '创建并发布' }}</button>
    </form>
    <form v-else class="panel form" @submit.prevent="publishVersion">
      <div class="editor-actions"><div><small>编辑现有 SKILL</small><h3>{{ selected.display_name }}</h3></div><button type="button" class="secondary" :disabled="busy" @click="emit('update:selectedId', null)">新建</button></div>
      <div class="skill-type-summary" :class="selected.skill_type"><strong>{{ selected.skill_type === 'orchestrator' ? '主控工作流程' : '普通能力' }}</strong><span>编辑会创建新版本；删除保留历史任务内容。</span></div>
      <section class="skill-version-history">
        <div class="version-history-heading"><strong>版本历史</strong><span>{{ selected.versions.length }} 个版本</span></div>
        <div class="version-history-list"><button v-for="version in [...selected.versions].reverse()" :key="version.id" type="button" :class="{ selected: selectedVersion?.id === version.id, latest: selected.latest_version_id === version.id }" @click="chooseVersion(version.id)"><b>v{{ version.version_no }}</b><em v-if="selected.latest_version_id === version.id">最新</em><small>{{ version.change_note || '无版本说明' }}</small><time>{{ formatTime(version.created_at) }}</time></button></div>
      </section>
      <div class="skill-delete-actions"><button type="button" class="secondary danger" :disabled="busy || !selectedVersion" @click="askDelete('version')">删除所选版本</button><button type="button" class="secondary danger" :disabled="busy" @click="askDelete('skill')">删除 SKILL</button></div>
      <section v-if="deleteTarget" class="skill-delete-confirm" role="alertdialog" aria-label="确认删除">
        <strong>确认删除 {{ deleteTarget.label }}？</strong>
        <p>{{ deleteTarget.kind === 'skill' ? '此 SKILL 及全部版本将从库中移除。' : '此版本将从版本历史中移除；删除最新版后会选择剩余的最新已发布版本。' }}历史任务固定的内容保留。若仍有智能体绑定，请先解除或更换绑定。</p>
        <div class="skill-delete-actions"><button type="button" class="danger" :disabled="busy" @click="confirmDelete">{{ busy ? '删除中…' : '确认删除' }}</button><button type="button" class="secondary" :disabled="busy" @click="deleteTarget = null">取消</button></div>
      </section>
      <label class="file-button">上传 skill.zip 并发布新版本<input type="file" accept=".zip" :disabled="busy" @change="importVersion" /></label>
      <button type="button" class="secondary" :disabled="busy || !selectedVersion" @click="downloadPackage">下载所选版本 skill.zip</button>
      <fieldset v-if="selectedVersion?.assets.length"><legend>所选版本附件</legend><div v-for="asset in selectedVersion.assets" :key="asset.id" class="asset-row"><span>{{ asset.relative_path }} · {{ Math.ceil(asset.size_bytes / 1024) }} KB</span><button type="button" :disabled="busy" @click="downloadAsset(asset.id, asset.relative_path)">下载</button></div></fieldset>
      <label>基于所选版本创建新版本<textarea v-model="markdown" class="code-input" rows="20" required /></label>
      <label>版本说明<input v-model="changeNote" maxlength="500" /></label>
      <fieldset><legend>依赖的 MCP</legend><label v-for="server in servers" :key="server.id" class="check"><input type="checkbox" :checked="selectedMcpIds.includes(server.id)" @change="selectedMcpIds = toggleMcp(selectedMcpIds, server.id, $event.target.checked)" />{{ server.display_name }}</label></fieldset>
      <ErrorNotice :message="error" />
      <button :disabled="busy">{{ busy ? '发布中…' : '发布新版本' }}</button>
    </form>
    <section class="panel skill-guide"><h3>版本原则</h3><p>已发布版本不会被覆盖。选择历史版本后进行编辑，同样会发布一个新版本。</p><p>主控 SKILL 定义工作流阶段；能力 SKILL 提供边界明确的分析或操作能力。</p></section>
  </div>
</template>
