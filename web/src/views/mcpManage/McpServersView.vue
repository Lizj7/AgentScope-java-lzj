<script setup>
import { onMounted, reactive, ref } from 'vue'
import ErrorNotice from '@/components/common/ErrorNotice.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { mcpServersListApi, mcpServersCreateApi, mcpServersTestApi, mcpServersUpdateApi } from '@/apis/mcpServers'
import { axiosApi } from "@/plugin/request/index.js"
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
  items.value = await mcpServersListApi();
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
    displayName: item.displayName,
    description: item.description,
    transport: item.transport === 'http' ? 'http' : 'stdio',
    command: item.command ?? '',
    args: item.argsJson.join('\n'),
    url: item.url ?? '',
    cwd: item.cwd ?? '',
    envRefs: JSON.stringify(item.envRefsJson, null, 2),
    headerRefs: JSON.stringify(item.headerEnvRefsJson, null, 2),
    allowlist: item.toolAllowlistJson.join(', '),
    executionTimeout: item.executionTimeout,
    status: item.status,
  })
  error.value = ''
  window.scrollTo({ top: 0, behavior: 'smooth' })
}
function parseMap(value, label) {
  let parsed
  try {
    parsed = JSON.parse(value || '{}')
  } catch {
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
    displayName: form.displayName.trim(),
    description: form.description.trim(),
    transport: form.transport,
    command: form.transport === 'stdio' ? form.command.trim() || null : null,
    argsJson: form.transport === 'stdio' ? form.args.split('\n').map((item) => item.trim()).filter(Boolean) : [],
    url: form.transport === 'http' ? form.url.trim() || null : null,
    cwd: form.transport === 'stdio' ? form.cwd.trim() || null : null,
    envRefsJson: form.transport === 'stdio' ? parseMap(form.envRefs, '环境变量引用') : {},
    headerEnvRefsJson: form.transport === 'http' ? parseMap(form.headerRefs, 'Header 引用') : {},
    toolAllowlistJson: form.allowlist.split(',').map((item) => item.trim()).filter(Boolean),
    executionTimeout: form.executionTimeout,
    status: form.status,
  }
}
async function save() {
  error.value = ''
  busy.value = true
  try {
    const body = payload()
    if (editingId.value) {
      await mcpServersUpdateApi(editingId.value, body);
    } else {
      await mcpServersCreateApi(body);
    }
    await load();
    reset()
  } catch (reason) {
    error.value = reason.message
  } finally {
    busy.value = false
  }
}
async function test(item) {
  testingId.value = item.id
  testErrors[item.id] = undefined
  try {
    testResults[item.id] = await mcpServersTestApi(item.id)
  } catch (reason) {
    testErrors[item.id] = reason.message
  } finally {
    testingId.value = null
  }
}
onMounted(() => void load().catch((reason) => {
 error.value = reason.message; 
}))
</script>

<template>
  <div class="mcp-view-container">
    <header class="mcp-view-header">
      <img
        class="mcp-view-img"
        src="@/assets/images/modules/agent/task.png"
        alt=""
      />
      <span class=""></span><h1>MCP 管理</h1>
    </header>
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
          <div>
            <strong>{{ item.displayName }}</strong><code>{{ item.name }}</code><p>{{ item.description || '暂无描述' }}</p><div class="chips"><span>{{ item.transport }}</span><span v-for="tool in item.toolAllowlistJson" :key="tool">{{ tool }}</span></div>
            <div v-if="testResults[item.id]" class="test-result">连接状态：{{ testResults[item.id]?.status }}；发现 {{ testResults[item.id]?.tools.length }} 个工具。</div>
            <ErrorNotice :message="testErrors[item.id] ?? ''" />
          </div>
          <div class="row-actions"><StatusBadge :status="item.status" /><button type="button" @click="edit(item)">编辑</button><button type="button" :disabled="testingId === item.id" @click="test(item)">{{ testingId === item.id ? '测试中…' : '测试连接' }}</button></div>
        </article>
      </section>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.mcp-view-container {
  display: flex;
  flex-direction: column;
  min-height: 100%;
  background-color: #f7f9fc;
  padding: 0px 24px 24px 24px;
  box-sizing: border-box;
}
.mcp-view-header { 
    display: flex; 
    justify-content: flex-start; 
    align-items: center; 
    gap: 14px; 
    height: 55px; 
    min-height: 55px; 
    border: 0; 
  }
  .mcp-view-img { 
    display: grid; 
    place-items: center; 
    border-radius: 8px; 
    margin-right: 12px;
  }
  .mcp-view-header h1 { 
      margin: 0; 
      font-size: 20px; 
      line-height: 1.4; 
      font-weight: 600; 
      background-image: linear-gradient(90deg, #5e7eff, #00a3e6, #4fc9c3);
      -webkit-background-clip: text;
      background-clip: text;
      color: transparent;
  }
.split { display: grid; grid-template-columns: minmax(360px, 430px) minmax(0, 1fr); gap: 20px; align-items: start; }
.panel { padding: 26px; border-radius: 10px; background: #fbfdff; border: 1px solid #e0ebfa; }
.panel-title { display: flex; align-items: center; justify-content: space-between; padding-bottom: 16px; border-bottom: 1px solid #e5edf8; }
.panel-title h3 { margin: 0; font-size: 16px; }
.panel-title span { color: #8a9ab1; font-size: 11px; }
.form { display: flex; flex-direction: column; gap: 16px; }
.form label { display: flex; flex-direction: column; gap: 7px; color: #65786f; font-size: 12px; }
.form input, .form textarea, .form select, .human-review input, .human-review textarea, .human-review select { width: 100%; padding: 10px 12px; color: #34465e; background: #ffffff; border: 1px solid #ccdcf2; border-radius: 8px; resize: vertical; }
.form button, .retry-button { padding: 11px 14px; color: #fff; background: #329bc6; border: 0; border-radius: 8px; font-weight: 600; cursor: pointer; }
.form button:hover, .retry-button:hover { background: #2687b3; }
.form button.secondary { color: #329bc6; background: #edf5fc; }
.form button.secondary:hover { background: #dfedfb; }
.form-hint { color: #82928c; font-size: 10px; line-height: 1.6; }
.form label.check { display: flex; flex-direction: row; align-items: center; gap: 8px; padding: 5px; }
.editor-actions { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.editor-actions h3 { margin: 3px 0 0; }
.editor-actions > button { width: auto; padding: 8px 12px; }
.form button.secondary { color: #329bc6; background: #edf5fc; }
.form button.secondary:hover { background: #dfedfb; }
.code-input { font-family: ui-monospace, SFMono-Regular, Menlo, monospace !important; font-size: 11px !important; line-height: 1.55 !important; }
.empty { padding: 65px 20px; color: #84948e; text-align: center; }
.empty.compact { padding: 32px 10px; }
.row { display: flex; align-items: flex-start; justify-content: space-between; gap: 24px; padding: 20px 3px; border-bottom: 1px solid #e6edf8; }
.row strong { font-family: "PingFang SC", "Microsoft YaHei", sans-serif; font-size: 16px; }
.row code { margin-left: 10px; color: #8b9a94; font-size: 10px; }
.row p { max-width: 650px; margin: 8px 0 0; color: #8a9ab1; font-size: 12px; line-height: 1.55; }
.chips { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 10px; }
.chips span { padding: 4px 8px; color: #587aa5; border: 1px solid #c8dcf8; border-radius: 20px; font-size: 9px; }
.chips .orchestrator { color: #fff; background: #329bc6; border-color: #329bc6; }
.test-result { margin-top: 12px; padding: 10px; color: #34704c; background: #e1efe4; border-radius: 7px; font-size: 11px; }
.row-actions { display: flex; flex-direction: column; align-items: flex-end; gap: 8px; white-space: nowrap; }
.row-actions button { padding: 6px 9px; color: #547ba5; background: #ffffff; border: 1px solid #ccdcf2; border-radius: 7px; cursor: pointer; font-size: 10px; }
</style>
