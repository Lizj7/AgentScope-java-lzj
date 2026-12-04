<script setup>
import { computed, onMounted, onScopeDispose, ref } from 'vue'
import { useRoute } from 'vue-router'
import UiIcon from '../components/common/UiIcon.vue'
const route = useRoute()
const collapsed = ref(window.innerWidth < 768)
let mobile = window.innerWidth < 768
function onResize() {
  const next = window.innerWidth < 768
  if (next !== mobile) collapsed.value = next
  mobile = next
}
onMounted(() => window.addEventListener('resize', onResize))
onScopeDispose(() => window.removeEventListener('resize', onResize))
const links = [
  { to: '/overview', label: '总览', icon: 'home' },
  { to: '/skills', label: 'SKILL 工作台', icon: 'skill' },
  { to: '/mcps', label: 'MCP 管理', icon: 'server' },
  { to: '/agents', label: '智能体编排', icon: 'agents' },
  { to: '/runs', label: '智能体任务', icon: 'task' },
  { to: '/relations', label: '客户关系', icon: 'relation' },
]
const currentLink = computed(() => links.find(link => route?.path?.startsWith(link.to)) || links[4])
defineProps({ title: { type: String, required: true }, eyebrow: { type: String, required: true } })
</script>

<template>
  <div class="app-shell" :class="{ 'sidebar-collapsed': collapsed }">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-mark"><UiIcon name="shield" /></span>
        <strong>风险智能体</strong>
      </div>
      <nav aria-label="主导航">
        <RouterLink v-for="link in links" :key="link.to" :to="link.to" :title="link.label" :class="{ 'router-link-active': link.to === '/runs' && route?.path === '/tasks' }">
          <UiIcon :name="link.icon" /><span>{{ link.label }}</span>
        </RouterLink>
      </nav>
      <div class="sidebar-extra"><slot name="sidebar" /></div>
      <div class="sidebar-foot"><span class="workspace-avatar"><UiIcon name="shield" /></span><span>风险分析工作台</span></div>
    </aside>
    <main>
      <div class="workspace-tabs">
        <button type="button" class="sidebar-toggle" :aria-label="collapsed ? '展开导航' : '收起导航'" :aria-expanded="!collapsed" @click="collapsed = !collapsed"><UiIcon name="collapse" :class="{ flipped: collapsed }" /></button>
        <RouterLink to="/overview" class="workspace-home" aria-label="工作台总览"><UiIcon name="home" /></RouterLink>
        <span class="workspace-tab">{{ title }}</span>
        <span class="workspace-context">风险分析工作台</span>
      </div>
      <header class="page-header">
        <span class="page-icon"><UiIcon :name="currentLink.icon" /></span><h1>{{ title }}</h1>
      </header>
      <div class="content"><slot /></div>
    </main>
  </div>
</template>
