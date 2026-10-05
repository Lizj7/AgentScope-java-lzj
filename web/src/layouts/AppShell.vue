<script setup>
const links = [
  { to: '/skills', label: 'SKILL 工作台' },
  { to: '/mcps', label: 'MCP 管理' },
  { to: '/agents', label: '智能体编排' },
  { to: '/runs', label: '智能体任务' },
]
defineProps({ title: { type: String, required: true }, eyebrow: { type: String, required: true } })
</script>

<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-mark">潮</span>
        <div><strong>潮汐</strong><small>Agent Platform Studio</small></div>
      </div>
      <nav aria-label="主导航">
        <RouterLink v-for="link in links" :key="link.to" :to="link.to">
          {{ link.label }}
        </RouterLink>
      </nav>
      <div class="sidebar-foot">AgentScope Java<br />TiDB · OpenAI 兼容网关</div>
    </aside>
    <main>
      <header class="page-header">
        <div><small>{{ eyebrow }}</small><h1>{{ title }}</h1></div>
        <span class="workspace-label">LOCAL WORKSPACE</span>
      </header>
      <div class="content"><slot /></div>
    </main>
  </div>
</template>
