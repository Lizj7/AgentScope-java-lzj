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
  // 内容是否换行，防止长文本/代码块溢出容器
  wrap: {
    type: Boolean,
    default: true,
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
  <div class="markdown-content" :class="{ 'is-wrap': wrap }" v-html="rendered"/>
</template>

<style scoped lang="scss">
.markdown-content {
  font-size: 25px;
  color: #333333;
  letter-spacing: 0;
  font-weight: 400;

  :deep(h2) {
    font-size: 30px;
  }

  // 开启换行模式：长文本和代码块自动换行，不溢出容器
  &.is-wrap {
    max-width: 100%;
    word-break: break-all;
    overflow-wrap: break-word;

    :deep(p, li, td, th, pre, code) {
      word-break: break-all;
      overflow-wrap: break-word;
    }
    :deep(pre, code) {
      white-space: pre-wrap;
    }
  }
}
</style>
