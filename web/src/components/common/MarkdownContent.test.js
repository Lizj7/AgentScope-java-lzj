import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import MarkdownContent from './MarkdownContent.vue'
describe('MarkdownContent', () => {
  it('disables raw HTML and secures external links', () => {
    const wrapper = mount(MarkdownContent, {
      props: { content: '<script>alert(1)</script>\n\n[OpenAI](https://openai.com)' },
    })
    expect(wrapper.find('script').exists()).toBe(false)
    expect(wrapper.html()).toContain('&lt;script&gt;')
    const link = wrapper.get('a')
    expect(link.attributes('target')).toBe('_blank')
    expect(link.attributes('rel')).toBe('noopener noreferrer')
  })
})
