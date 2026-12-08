<script setup>
import { computed } from 'vue';
import MarkdownIt from 'markdown-it';

const props = defineProps({
  content: {
    type: String,
    required: true,
  },
  options: {
    type: Object,
    default: () => ({}),
  },
})

const md = new MarkdownIt({ html: false, linkify: true, breaks: true, ...props.options })
const defaultLinkOpen = md.renderer.rules.link_open
md.renderer.rules.link_open = (tokens, index, options, env, self) => {
  tokens[index]?.attrSet('target', '_blank')
  tokens[index]?.attrSet('rel', 'noopener noreferrer')
  return defaultLinkOpen?.(tokens, index, options, env, self) ?? self.renderToken(tokens, index, options)
}
const rendered = computed(() => md.render(props.content || ''))
</script>

<template>
  <!-- markdown-it is configured with raw HTML disabled. -->
  <div class="markdown-content" v-html="rendered"/>
</template>

<style scoped lang="scss">
.markdown-content {
  font-size: 28px;
  color: #333333;
  letter-spacing: 0;
  font-weight: 400;
}
</style>
