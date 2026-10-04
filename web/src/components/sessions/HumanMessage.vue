<script setup>
import MarkdownContent from '../common/MarkdownContent.vue'
const props = defineProps({ role: { type: String, required: true }, content: { type: String, required: true }, metadata: { type: Object, required: true } })
</script>

<template>
  <article class="message" :class="role">
    <small>{{ role === 'user' ? '用户 / 人工审核' : '智能体' }}</small>
    <template v-if="metadata.kind === 'human_review'">
      <strong>人工审核已提交</strong>
      <p>主体：{{ metadata.subject_entity || '—' }}；纳入企业：{{ metadata.confirmed_customer_count ?? '—' }}</p>
      <p v-if="metadata.comment">意见：{{ metadata.comment }}</p>
    </template>
    <template v-else-if="metadata.kind === 'workflow_retry'"><strong>本阶段已请求重试</strong><p>{{ content }}</p></template>
    <MarkdownContent v-else-if="role === 'assistant'" :content="content" />
    <p v-else>{{ content }}</p>
  </article>
</template>
