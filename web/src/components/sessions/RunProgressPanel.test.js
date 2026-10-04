import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import RunProgressPanel from './RunProgressPanel.vue'
const event = (id, event_type, payload_json) => ({ id, run_id: 'r1', event_type, payload_json })
describe('live analysis progress', () => {
  it('appends streamed text and updates tool completion while still running', async () => {
    const events = [event('e1', 'TEXT_BLOCK_DELTA', { reply_id: 'reply', block_id: 'b1', text: '开始分析' })]
    const wrapper = mount(RunProgressPanel, { props: { events, running: true, currentStage: 'risk_propagation' } })
    expect(wrapper.text()).toContain('开始分析')
    await wrapper.setProps({ events: [...events,
      event('e2', 'TEXT_BLOCK_DELTA', { reply_id: 'reply', block_id: 'b1', text: '，新增风险证据' }),
      event('e3', 'TOOL_CALL_START', { tool_call_id: 't1', tool_name: 'search_customers' }),
    ] })
    expect(wrapper.find('.markdown-content').text()).toContain('开始分析，新增风险证据')
    expect(wrapper.find('.tool').text()).toContain('执行中')
    await wrapper.setProps({ events: [...wrapper.props('events'),
      event('e4', 'TOOL_RESULT_END', { tool_call_id: 't1', tool_name: 'search_customers', state: 'SUCCESS' }),
    ] })
    expect(wrapper.findAll('.tool')).toHaveLength(1)
    expect(wrapper.find('.tool').text()).toContain('已完成')
    expect(wrapper.find('.stream-wait').exists()).toBe(true)
    await wrapper.setProps({ running: false })
    expect(wrapper.find('.stream-wait').exists()).toBe(false)
    expect(wrapper.text()).toContain('新增风险证据')
  })
})
