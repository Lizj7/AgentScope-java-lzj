<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppShell from '../layouts/AppShell.vue'
import ErrorNotice from '../components/common/ErrorNotice.vue'
import SkillBuilderPanel from '../components/skills/SkillBuilderPanel.vue'
import SkillQuickPanel from '../components/skills/SkillQuickPanel.vue'
import { skillsApi } from '../api/modules/skills'
import { mcpServersApi } from '../api/modules/mcp-servers'
import { skillBuilderApi } from '../api/modules/skill-builder'
import { latestPublishedVersion } from '../utils/display'
const mode = ref('conversation')
const route = useRoute()
const router = useRouter()
const showingLibrary = computed(() => route.path === '/skills/library')
const skills = ref([])
const servers = ref([])
const builders = ref([])
const selectedId = ref(null)
const error = ref('')
async function load(keepId) {
  const [nextSkills, nextServers, nextBuilders] = await Promise.all([
    skillsApi.list(), mcpServersApi.list(), skillBuilderApi.list(),
  ])
  skills.value = nextSkills
  servers.value = nextServers
  builders.value = nextBuilders
  if (keepId)
    selectedId.value = keepId
}
function updateBuilder(value) {
  builders.value = [value, ...builders.value.filter((item) => item.id !== value.id)]
}
function openSkill(id) {
  mode.value = 'quick'
  selectedId.value = id
  void router.push('/skills')
}
async function handlePublished(id) {
  await load(id)
  openSkill(id)
}
onMounted(() => void load().catch((reason) => { error.value = reason.message; }))
</script>

<template>
  <AppShell title="SKILL 工作台" eyebrow="CAPABILITY LIBRARY">
    <nav class="mode-switch skill-views" aria-label="SKILL 视图">
      <RouterLink to="/skills" :class="{ active: !showingLibrary }" :aria-current="!showingLibrary ? 'page' : undefined">创建 / 编辑</RouterLink>
      <RouterLink to="/skills/library" :class="{ active: showingLibrary }" :aria-current="showingLibrary ? 'page' : undefined">SKILL 库 · {{ skills.length }}</RouterLink>
    </nav>
    <ErrorNotice :message="error" />
    <div v-show="!showingLibrary" class="skill-workspace">
      <div class="mode-switch"><button type="button" :class="{ active: mode === 'conversation' }" @click="mode = 'conversation'">对话创建</button><button type="button" :class="{ active: mode === 'package' }" @click="mode = 'package'">ZIP 导入</button><button type="button" :class="{ active: mode === 'quick' }" @click="mode = 'quick'">快速创建 / 编辑</button><span>将需求沉淀为可版本化的 SKILL.md 与资源目录</span></div>
      <SkillBuilderPanel v-if="mode === 'conversation'" :builders="builders" :servers="servers" :skills="skills" @updated="updateBuilder" @published="handlePublished" />
      <SkillBuilderPanel v-else-if="mode === 'package'" package-mode :builders="builders" :servers="servers" :skills="skills" @updated="updateBuilder" @published="handlePublished" />
      <SkillQuickPanel v-else v-model:selected-id="selectedId" :skills="skills" :servers="servers" @changed="(id) => void load(id)" />
    </div>
    <section v-if="showingLibrary" class="skill-library" aria-label="SKILL 库">
      <div class="panel-title"><div><h3>我的 SKILL</h3><p class="form-hint">选择一个 SKILL 查看版本或继续编辑。</p></div><span>{{ skills.length }} 项</span></div>
      <div v-if="!skills.length" class="empty">还没有 SKILL，先创建一个领域能力。</div>
      <div v-else class="skill-card-grid">
        <button v-for="skill in skills" :key="skill.id" type="button" class="skill-card" :class="{ selected: selectedId === skill.id }" @click="openSkill(skill.id)">
          <span class="skill-card-top"><span class="skill-card-mark" :class="skill.skill_type">{{ skill.skill_type === 'orchestrator' ? '流' : '能' }}</span><span class="status-badge">{{ skill.skill_type === 'orchestrator' ? '主控流程' : '能力模块' }}</span></span>
          <strong class="skill-card-title">{{ skill.display_name }}</strong>
          <code class="skill-card-name">{{ skill.name }}</code>
          <p class="skill-card-description">{{ skill.description || '暂无描述' }}</p>
          <div class="chips skill-card-dependencies"><span v-for="requirement in skill.mcp_requirements.slice(0, 3)" :key="requirement.id">MCP · {{ requirement.mcp_server_display_name }}</span><span v-if="skill.mcp_requirements.length > 3">另 {{ skill.mcp_requirements.length - 3 }} 项依赖</span></div>
          <span class="skill-card-footer"><span>v{{ latestPublishedVersion(skill)?.version_no ?? '—' }} · {{ skill.versions.length }} 个版本</span><span>编辑 SKILL →</span></span>
        </button>
      </div>
    </section>
  </AppShell>
</template>
