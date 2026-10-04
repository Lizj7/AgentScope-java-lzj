<script setup>
import { reactive, ref, watch } from 'vue'
import ErrorNotice from '../common/ErrorNotice.vue'
import { skillBuilderApi } from '../../api/modules/skill-builder'
const props = defineProps({ builders: { type: Array, required: true }, servers: { type: Array, required: true }, skills: { type: Array, required: true }, packageMode: { type: Boolean, default: false } })
const emit = defineEmits(['updated', 'published'])
const selectedId = ref(null)
const builder = ref(null)
const startMessage = ref('')
const reply = ref('')
const resourceType = ref('reference')
const selectedMcpIds = ref([])
const draft = reactive({ name: '', displayName: '', description: '', skillType: 'capability', markdown: '' })
const busy = ref(false)
const error = ref('')
const importedFileName = ref('')
watch(() => props.builders, (values) => {
  if (!selectedId.value)
    return
  const updated = values.find((item) => item.id === selectedId.value)
  if (updated)
    sync(updated, false, false)
}, { deep: true })
function sync(value, resetMcp = false, notify = true) {
  builder.value = value
  selectedId.value = value.id
  Object.assign(draft, {
    name: value.suggested_name, displayName: value.suggested_display_name,
    description: value.suggested_description, skillType: value.suggested_skill_type,
    markdown: value.draft_markdown,
  })
  if (resetMcp)
    selectedMcpIds.value = []
  if (notify)
    emit('updated', value)
}
function choose(value) {
  error.value = ''
  sync(value, true)
}
async function withBusy(action) {
  busy.value = true
  error.value = ''
  try {
    await action()
  }
  catch (reason) {
    error.value = reason.message
  }
  finally {
    busy.value = false
  }
}
function start() {
  void withBusy(async () => {
    const value = await skillBuilderApi.create(startMessage.value)
    startMessage.value = ''
    sync(value, true)
  })
}
function send() {
  if (!builder.value)
    return
  void withBusy(async () => {
    const value = await skillBuilderApi.send(builder.value.id, reply.value)
    reply.value = ''
    sync(value)
  })
}
function saveDraft() {
  if (!builder.value)
    return
  void withBusy(async () => sync(await skillBuilderApi.updateDraft(builder.value.id, {
    suggested_name: draft.name, suggested_display_name: draft.displayName,
    suggested_description: draft.description, suggested_skill_type: draft.skillType,
    draft_markdown: draft.markdown,
  })))
}
async function upload(event) {
  const input = event.target
  const files = Array.from(input.files ?? [])
  if (!builder.value || !files.length)
    return
  await withBusy(async () => {
    const successes = []
    for (const file of files) {
      if (file.size > 20 * 1024 * 1024)
        throw new Error(`${file.name} 超过 20 MB${successes.length ? `；已上传：${successes.join('、')}` : ''}`)
      const directory = resourceType.value === 'script' ? 'scripts' : resourceType.value === 'reference' ? 'references' : 'assets'
      try {
        await skillBuilderApi.uploadFile(builder.value.id, resourceType.value, `${directory}/${file.name}`, file)
      }
      catch (reason) {
        const completed = successes.length ? `；已成功上传：${successes.join('、')}` : '；此前没有文件上传成功'
        throw new Error(`${file.name} 上传失败：${reason.message}${completed}`)
      }
      successes.push(file.name)
    }
    sync(await skillBuilderApi.get(builder.value.id))
  })
  input.value = ''
}
async function importPackage(event) {
  const input = event.target
  const file = input.files?.[0]
  if (!file)
    return
  await withBusy(async () => {
    if (file.size > 120 * 1024 * 1024)
      throw new Error('ZIP 文件超过 120 MB')
    sync(await skillBuilderApi.importPackage(file), true)
    importedFileName.value = file.name
  })
  input.value = ''
}
function downloadPackage() {
  if (!builder.value)
    return
  void withBusy(async () => {
    if (builder.value.status !== 'published') {
      sync(await skillBuilderApi.updateDraft(builder.value.id, {
        suggested_name: draft.name, suggested_display_name: draft.displayName,
        suggested_description: draft.description, suggested_skill_type: draft.skillType,
        draft_markdown: draft.markdown,
      }))
    }
    await skillBuilderApi.downloadPackage(builder.value.id)
  })
}
function downloadAsset(id, path) {
  if (!builder.value)
    return
  void withBusy(() => skillBuilderApi.downloadAsset(builder.value.id, id, path.split('/').pop()))
}
function removeAsset(id) {
  if (!builder.value)
    return
  void withBusy(async () => {
    await skillBuilderApi.deleteAsset(builder.value.id, id)
    sync(await skillBuilderApi.get(builder.value.id))
  })
}
function publish() {
  if (!builder.value)
    return
  void withBusy(async () => {
    const skill = await skillBuilderApi.publish(builder.value.id, {
      name: draft.name, display_name: draft.displayName, description: draft.description,
      skill_type: draft.skillType, markdown: draft.markdown, mcp_server_ids: selectedMcpIds.value,
    }, props.skills.find((skill) => skill.name === draft.name)?.id)
    sync(await skillBuilderApi.get(builder.value.id))
    emit('published', skill.id)
  })
}
</script>

<template>
  <div class="builder-grid" :class="{ 'package-builder': packageMode }">
    <section v-if="packageMode" class="panel form package-import">
      <small>IMPORT SKILL PACKAGE</small>
      <h3>从 ZIP 创建 SKILL</h3>
      <p>上传已有技能包，检查名称、说明和附件后发布到 SKILL 库。</p>
      <label class="file-button">{{ busy ? '正在处理…' : '上传 ZIP 技能包' }}<input type="file" accept=".zip,application/zip" :disabled="busy" @change="importPackage" /></label>
      <p v-if="importedFileName" class="package-import-result">已导入：{{ importedFileName }}<br />{{ builder?.assets.length ?? 0 }} 个资源附件</p>
      <ErrorNotice :message="error" />
      <h4>技能包结构</h4>
      <pre class="package-structure">SKILL.md
scripts/       脚本（可选）
references/    参考资料（可选）
assets/        素材（可选）</pre>
      <small>SKILL.md 需包含 name、description 元信息。ZIP ≤ 120 MB，解压后 ≤ 100 MB。</small>
    </section>
    <section v-else class="panel builder-sessions">
      <div class="panel-title"><h3>创建会话</h3><button type="button" @click="selectedId = null; builder = null; error = ''">＋ 新会话</button></div>
      <ErrorNotice v-if="!builder" :message="error" />
      <div v-if="!builders.length" class="empty compact">暂无会话</div>
      <button v-for="item in builders" :key="item.id" type="button" class="builder-session" :class="{ selected: selectedId === item.id }" @click="choose(item)"><strong>{{ item.suggested_display_name || item.title }}</strong><span>{{ item.suggested_skill_type === 'orchestrator' ? '主控流程' : '能力' }} · {{ item.readiness }}% · {{ item.status }}</span><small>{{ item.title }}</small></button>
    </section>
    <form v-if="!packageMode && !builder" class="panel form builder-start" @submit.prevent="start"><small>CONVERSATIONAL CREATOR</small><h3>你想让这个 SKILL 做什么？</h3><p>描述使用场景、痛点或真实例子，创建器会逐步追问并生成草稿。</p><label>初始需求<textarea v-model="startMessage" rows="14" required maxlength="20000" /></label><ErrorNotice :message="error" /><button :disabled="busy">{{ busy ? '正在理解需求…' : '开始对话' }}</button></form>
    <section v-else-if="!packageMode && builder" class="panel builder-chat">
      <div class="builder-chat-head"><div><small>SKILL CREATOR</small><h3>{{ builder.suggested_display_name || builder.title }}</h3></div><div class="readiness"><span :style="{ width: `${builder.readiness}%` }" /><b>{{ builder.readiness }}%</b></div></div>
      <div class="builder-messages"><article v-for="message in builder.messages" :key="message.id" class="builder-message" :class="message.role"><small>{{ message.role === 'user' ? '你' : '创建器' }}</small><div>{{ message.content }}</div></article><div v-if="busy" class="builder-thinking">正在处理并更新草稿…</div></div>
      <form v-if="builder.status !== 'published'" class="builder-reply" @submit.prevent="send"><textarea v-model="reply" rows="3" required maxlength="20000" /><button :disabled="busy">发送</button></form>
    </section>
    <section class="panel form builder-draft">
      <div v-if="!builder" class="empty">{{ packageMode ? '上传 ZIP 后，这里会展示 SKILL.md 和资源附件，确认后即可发布。' : '开始对话后，这里会生成 SKILL.md。' }}</div>
      <template v-else>
        <div class="editor-actions"><div><small>{{ packageMode ? '导入预览 / 编辑' : '实时草稿' }}</small><h3>SKILL.md</h3></div><span class="status-badge">{{ builder.status }}</span><button type="button" class="secondary" :disabled="busy" @click="downloadPackage">下载 skill.zip</button></div>
        <label>类型<select v-model="draft.skillType" :disabled="builder.status === 'published'"><option value="orchestrator">主控工作流程</option><option value="capability">普通能力</option></select></label>
        <label>标识<input v-model="draft.name" :disabled="builder.status === 'published'" required pattern="[a-z0-9][a-z0-9-]*" /></label>
        <label>显示名称<input v-model="draft.displayName" :disabled="builder.status === 'published'" required /></label>
        <label>描述<textarea v-model="draft.description" :disabled="builder.status === 'published'" rows="3" /></label>
        <label>SKILL.md<textarea v-model="draft.markdown" :disabled="builder.status === 'published'" class="code-input" rows="16" /></label>
        <div v-if="builder.missing_information.length" class="builder-gaps"><strong>仍待确认</strong><span v-for="item in builder.missing_information" :key="item">{{ item }}</span></div>
        <fieldset><legend>资源附件</legend><div v-for="asset in builder.assets" :key="asset.id" class="asset-row"><span><b>{{ asset.relative_path }}</b><small>{{ Math.ceil(asset.size_bytes / 1024) }} KB</small></span><button type="button" :disabled="busy" @click="downloadAsset(asset.id, asset.relative_path)">下载</button><button v-if="builder.status !== 'published'" type="button" @click="removeAsset(asset.id)">移除</button></div><div v-if="builder.status !== 'published'" class="asset-upload"><select v-model="resourceType"><option value="script">scripts/ 脚本</option><option value="reference">references/ 参考资料</option><option value="asset">assets/ 素材</option></select><label class="file-button">上传附件<input type="file" multiple :disabled="busy" @change="upload" /></label></div><small>支持文本、PDF、图片等附件；单文件 ≤ 20 MB，整个包解压后 ≤ 100 MB；脚本上传后不会自动执行。</small></fieldset>
        <fieldset><legend>依赖的 MCP</legend><label v-for="server in servers" :key="server.id" class="check"><input v-model="selectedMcpIds" type="checkbox" :value="server.id" :disabled="builder.status === 'published'" />{{ server.display_name }}</label></fieldset>
        <ErrorNotice :message="error" />
        <div v-if="builder.status !== 'published'" class="draft-actions"><button type="button" class="secondary" :disabled="busy" @click="saveDraft">保存草稿</button><button type="button" :disabled="busy || !draft.markdown" @click="publish">{{ skills.some((skill) => skill.name === draft.name) ? '发布为已有 SKILL 的新版本' : '发布 SKILL' }}</button></div>
      </template>
    </section>
  </div>
</template>
