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

it('expands separate calls with streamed details and explains missing historical details', () => {
  const wrapper = mount(RunProgressPanel, { props: { events: [
    event('1', 'TOOL_CALL_START', { tool_call_id: 'a', tool_name: 'lookup' }),
    event('2', 'TOOL_CALL_DELTA', { tool_call_id: 'a', delta: '{"code":' }),
    event('3', 'TOOL_CALL_DELTA', { tool_call_id: 'a', delta: '"123"}' }),
    event('4', 'TOOL_RESULT_TEXT_DELTA', { tool_call_id: 'a', delta: 'found' }),
    event('5', 'TOOL_RESULT_END', { tool_call_id: 'a', state: 'SUCCESS' }),
    event('6', 'TOOL_CALL_START', { tool_call_id: 'b', tool_name: 'lookup' }),
  ], running: false } })
  expect(wrapper.findAll('details summary')).toHaveLength(2)
  const tools = wrapper.findAll('.tool-detail-body')
  expect(tools[0].text()).toContain('"code": "123"')
  expect(tools[0].text()).toContain('found')
  expect(tools[1].text()).toContain('此执行记录未保存调用参数')
})
it('removes only exact final responses from progress', () => {
  const wrapper = mount(RunProgressPanel, { props: { events: [
    event('1', 'TEXT_BLOCK_DELTA', { reply_id: 'a', block_id: '1', text: '正在整理最终报告' }),
    event('2', 'TEXT_BLOCK_DELTA', { reply_id: 'b', block_id: '1', text: '报告正文' }),
    event('3', 'FINAL_MESSAGE', { text: '报告正文' }),
  ] } })
  expect(wrapper.findAll('.markdown-content')).toHaveLength(1)
  expect(wrapper.text()).toContain('正在整理最终报告')
})
