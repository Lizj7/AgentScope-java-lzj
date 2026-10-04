<script setup>
import { onMounted, reactive, ref } from 'vue'
import AppShell from '../layouts/AppShell.vue'
import ErrorNotice from '../components/common/ErrorNotice.vue'
import StatusBadge from '../components/common/StatusBadge.vue'
import { mcpServersApi } from '../api/modules/mcp-servers'
const blank = () => ({
  name: '', displayName: '', description: '', transport: 'stdio', command: '', args: '',
  url: '', cwd: '', envRefs: '{}', headerRefs: '{}', allowlist: '', executionTimeout: 30,
  status: 'active',
})
const form = reactive(blank())
const items = ref([])
const editingId = ref(null)
const busy = ref(false)
const error = ref('')
const testResults = reactive({})
const testErrors = reactive({})
const testingId = ref(null)
async function load() {
  items.value = await mcpServersApi.list()
}
function reset() {
  Object.assign(form, blank())
  editingId.value = null
  error.value = ''
}
function edit(item) {
  editingId.value = item.id
  Object.assign(form, {
    name: item.name,
    displayName: item.display_name,
    description: item.description,
    transport: item.transport === 'http' ? 'http' : 'stdio',
    command: item.command ?? '',
    args: item.args_json.join('\n'),
    url: item.url ?? '',
    cwd: item.cwd ?? '',
    envRefs: JSON.stringify(item.env_refs_json, null, 2),
    headerRefs: JSON.stringify(item.header_env_refs_json, null, 2),
    allowlist: item.tool_allowlist_json.join(', '),
    executionTimeout: item.execution_timeout,
    status: item.status,
  })
  error.value = ''
  window.scrollTo({ top: 0, behavior: 'smooth' })
}
function parseMap(value, label) {
  let parsed
  try {
    parsed = JSON.parse(value || '{}')
  }
  catch {
    throw new Error(`${label} 必须是合法 JSON 对象`)
  }
  if (!parsed || Array.isArray(parsed) || typeof parsed !== 'object'
    || Object.values(parsed).some((item) => typeof item !== 'string')) {
    throw new Error(`${label} 必须是“名称 → 环境变量名”的字符串对象`)
  }
  return parsed
}
function payload() {
  return {
    name: form.name.trim(),
    display_name: form.displayName.trim(),
    description: form.description.trim(),
    transport: form.transport,
    command: form.transport === 'stdio' ? form.command.trim() || null : null,
    args_json: form.transport === 'stdio' ? form.args.split('\n').map((item) => item.trim()).filter(Boolean) : [],
    url: form.transport === 'http' ? form.url.trim() || null : null,
    cwd: form.transport === 'stdio' ? form.cwd.trim() || null : null,
    env_refs_json: form.transport === 'stdio' ? parseMap(form.envRefs, '环境变量引用') : {},
    header_env_refs_json: form.transport === 'http' ? parseMap(form.headerRefs, 'Header 引用') : {},
    tool_allowlist_json: form.allowlist.split(',').map((item) => item.trim()).filter(Boolean),
    execution_timeout: form.executionTimeout,
    status: form.status,
  }
}
async function save() {
  error.value = ''
  busy.value = true
  try {
    const body = payload()
    if (editingId.value)
      await mcpServersApi.update(editingId.value, body)
    else
      await mcpServersApi.create(body)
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
async function test(item) {
  testingId.value = item.id
  testErrors[item.id] = undefined
  try {
    testResults[item.id] = await mcpServersApi.test(item.id)
  }
  catch (reason) {
    testErrors[item.id] = reason.message
  }
  finally {
    testingId.value = null
  }
}
onMounted(() => void load().catch((reason) => { error.value = reason.message; }))
</script>

<template>
  <AppShell title="MCP 管理" eyebrow="TOOL GATEWAY">
    <div class="split">
      <form class="panel form" @submit.prevent="save">
        <div class="editor-actions"><h3>{{ editingId ? '编辑 MCP' : '注册 MCP' }}</h3><button v-if="editingId" type="button" class="secondary" @click="reset">取消编辑</button></div>
        <label>标识<input v-model="form.name" required pattern="[a-z0-9][a-z0-9_-]*" /></label>
        <label>显示名称<input v-model="form.displayName" required maxlength="160" /></label>
        <label>描述<textarea v-model="form.description" rows="3" maxlength="2000" /></label>
        <label>传输方式<select v-model="form.transport"><option value="stdio">stdio</option><option value="http">HTTP</option></select></label>
        <template v-if="form.transport === 'stdio'">
          <label>命令<input v-model="form.command" required placeholder="python" /></label>
          <label>参数（每行一项）<textarea v-model="form.args" rows="4" /></label>
          <label>工作目录<input v-model="form.cwd" /></label>
          <label>环境变量引用 JSON<textarea v-model="form.envRefs" class="code-input" rows="5" /></label>
        </template>
        <template v-else>
          <label>服务 URL<input v-model="form.url" required type="url" /></label>
          <label>Header 引用 JSON<textarea v-model="form.headerRefs" class="code-input" rows="5" /></label>
        </template>
        <label>工具白名单（逗号分隔）<input v-model="form.allowlist" /></label>
        <label>执行超时（秒）<input v-model.number="form.executionTimeout" type="number" min="1" max="300" required /></label>
        <label>状态<select v-model="form.status"><option value="active">active</option><option value="disabled">disabled</option></select></label>
        <small class="form-hint">只填写环境变量名引用，不要在配置中写入密码、Token 或 API Key。</small>
        <ErrorNotice :message="error" />
        <button :disabled="busy">{{ busy ? '保存中…' : editingId ? '保存修改' : '注册 MCP' }}</button>
      </form>
      <section class="panel list">
        <div class="panel-title"><h3>已注册服务</h3><span>{{ items.length }} 项</span></div>
        <div v-if="!items.length" class="empty">尚未注册 MCP 服务。</div>
        <article v-for="item in items" :key="item.id" class="row mcp-row">
          <div><strong>{{ item.display_name }}</strong><code>{{ item.name }}</code><p>{{ item.description || '暂无描述' }}</p><div class="chips"><span>{{ item.transport }}</span><span v-for="tool in item.tool_allowlist_json" :key="tool">{{ tool }}</span></div>
            <div v-if="testResults[item.id]" class="test-result">连接状态：{{ testResults[item.id]?.status }}；发现 {{ testResults[item.id]?.tools.length }} 个工具。</div>
            <ErrorNotice :message="testErrors[item.id] ?? ''" />
          </div>
          <div class="row-actions"><StatusBadge :status="item.status" /><button type="button" @click="edit(item)">编辑</button><button type="button" :disabled="testingId === item.id" @click="test(item)">{{ testingId === item.id ? '测试中…' : '测试连接' }}</button></div>
        </article>
      </section>
    </div>
  </AppShell>
</template>
