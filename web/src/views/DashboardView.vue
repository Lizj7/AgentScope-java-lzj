<script setup>
import { onMounted, ref } from 'vue'
import AppShell from '../layouts/AppShell.vue'
import { healthApi } from '../api/modules/health'
const health = ref(null)
onMounted(async () => {
  try {
    health.value = await healthApi.get()
  }
  catch {
    health.value = null
  }
})
</script>

<template>
  <AppShell title="智能体开发控制台" eyebrow="OVERVIEW">
    <section class="hero">
      <div>
        <h2>从需求到智能体，<br /><em>让能力自由组合。</em></h2>
        <p>以主控 SKILL 驱动流程，组合领域能力，并在关键判断处由人确认。</p>
      </div>
      <div class="pulse" :class="{ offline: health?.status !== 'ok' }">
        <span /><b>{{ health?.status === 'ok' ? '系统在线' : '等待后端' }}</b>
        <small>{{ health?.database ?? 'agentscope_platform' }}</small>
      </div>
    </section>
    <div class="metric-grid">
      <article class="metric"><small>运行时</small><strong>AgentScope Java</strong><p>SKILL 驱动 + HITL</p></article>
      <article class="metric"><small>模型</small><strong>{{ health?.default_model ?? '模型网关' }}</strong><p>{{ health?.model_configured ? 'API Key 已配置' : '等待 API Key' }}</p></article>
      <article class="metric"><small>数据层</small><strong>TiDB</strong><p>agentscope_platform</p></article>
    </div>
  </AppShell>
</template>
