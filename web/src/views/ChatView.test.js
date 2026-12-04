import { mount, flushPromises } from '@vue/test-utils'
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import ChatView from './ChatView.vue'
import { agentsApi } from '../api/modules/agents'
import { modelsApi } from '../api/modules/models'
import { conversationsApi } from '../api/modules/conversations'
vi.mock('../api/modules/agents', () => ({ agentsApi: { list: vi.fn() } }))
vi.mock('../api/modules/models', () => ({ modelsApi: { list: vi.fn() } }))
vi.mock('../api/modules/conversations', () => ({ conversationsApi: { list: vi.fn(), agentOptions: vi.fn(), create: vi.fn(), send: vi.fn(), get: vi.fn() } }))
const { route, replace } = vi.hoisted(() => ({ route: { query: {} }, replace: vi.fn() }))
vi.mock('vue-router', () => ({ useRoute: () => route, useRouter: () => ({ replace }) }))
const chat = (messages = []) => ({ id: 'c1', title: '聊天', status: 'idle', model_name: 'model', messages })
const reply = (body, prior = []) => chat([...prior,
  { id: `u${prior.length}`, role: 'user', content: body.content, status: 'succeeded', request_id: body.request_id, agent_id: body.agent_id },
  { id: `a${prior.length}`, role: 'assistant', content: '回复内容', status: 'succeeded', agent_id: body.agent_id },
])
let wrapper
beforeEach(() => {
  vi.clearAllMocks()
  window.sessionStorage.clear()
  route.query = {}
  agentsApi.list.mockResolvedValue([{ id: 'a1', name: '舆情分析', description: '专业分析' }])
  modelsApi.list.mockResolvedValue({ default_model: 'model', models: ['model'] })
  conversationsApi.list.mockResolvedValue([])
  conversationsApi.agentOptions.mockResolvedValue([])
  conversationsApi.create.mockResolvedValue(chat())
  conversationsApi.send.mockImplementation(async (id, body) => reply(body))
})
afterEach(() => { wrapper?.unmount(); vi.useRealTimers() })
async function view() {
  wrapper = mount(ChatView, { global: { stubs: { AppShell: { template: '<div><slot /></div>' }, RouterLink: true } } })
  await flushPromises()
  return wrapper
}
it('sends ordinary messages without any agents and reuses the conversation', async () => {
  agentsApi.list.mockResolvedValue([])
  await view()
  await wrapper.get('textarea').setValue('我叫小李')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(conversationsApi.send).toHaveBeenLastCalledWith('c1', expect.objectContaining({ content: '我叫小李', agent_id: null }), expect.any(Function), expect.any(AbortSignal))
  await wrapper.get('textarea').setValue('我叫什么？')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(conversationsApi.create).toHaveBeenCalledTimes(1)
  expect(conversationsApi.send).toHaveBeenLastCalledWith('c1', expect.objectContaining({ content: '我叫什么？', agent_id: null }), expect.any(Function), expect.any(AbortSignal))
})
it('selects a structured mention only for one turn and restores normal chat afterwards', async () => {
  await view()
  await wrapper.get('textarea').setValue('@舆情')
  const editor = wrapper.get('textarea').element
  editor.selectionStart = editor.value.length
  await wrapper.get('textarea').trigger('input')
  expect(wrapper.find('.chat-agent-picker').exists()).toBe(true)
  await wrapper.get('.chat-agent-picker button').trigger('click')
  expect(wrapper.get('textarea').element.value).toBe('')
  await wrapper.get('textarea').setValue('分析新闻')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(conversationsApi.send).toHaveBeenLastCalledWith('c1', expect.objectContaining({ content: '分析新闻', agent_id: 'a1' }), expect.any(Function), expect.any(AbortSignal))
  expect(wrapper.find('.chat-mention').exists()).toBe(false)
  await wrapper.get('textarea').setValue('解释一下')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(conversationsApi.send).toHaveBeenLastCalledWith('c1', expect.objectContaining({ agent_id: null }), expect.any(Function), expect.any(AbortSignal))
})
it('email addresses and unselected @ text remain ordinary chat', async () => {
  await view()
  await wrapper.get('textarea').setValue('邮箱是 test@example.com')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(conversationsApi.send).toHaveBeenLastCalledWith('c1', expect.objectContaining({ agent_id: null }), expect.any(Function), expect.any(AbortSignal))
})
it('keeps draft and request ID after transport failure, allowing safe resubmission', async () => {
  await view()
  conversationsApi.send.mockRejectedValueOnce(new Error('network lost'))
  conversationsApi.get.mockResolvedValue(chat())
  await wrapper.get('textarea').setValue('hello')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  const firstId = conversationsApi.send.mock.calls[0][1].request_id
  expect(wrapper.get('textarea').element.value).toBe('hello')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  expect(conversationsApi.send.mock.calls[1][1].request_id).toBe(firstId)
  expect(conversationsApi.create).toHaveBeenCalledTimes(1)
})
it('opens a persisted conversation from its URL and retries failed messages with the same ID', async () => {
  route.query = { conversation: 'c1' }
  const failed = { id: 'm1', role: 'user', content: '失败的问题', status: 'failed', error_message: '生成失败', request_id: 'retry-id', agent_id: null, model_name: 'model' }
  conversationsApi.get.mockResolvedValue(chat([failed]))
  await view()
  expect(wrapper.text()).toContain('失败的问题')
  await wrapper.findAll('button').find(button => button.text() === '重试此消息').trigger('click')
  await flushPromises()
  expect(conversationsApi.send).toHaveBeenCalledWith('c1', { content: '失败的问题', request_id: 'retry-id', agent_id: null, model_name: 'model' }, expect.any(Function), expect.any(AbortSignal))
  expect(conversationsApi.create).not.toHaveBeenCalled()
})

it('renders streamed text before completion and clears the accepted input immediately', async () => {
  let receive
  let complete
  conversationsApi.send.mockImplementation((id, body, onEvent) => {
    receive = onEvent
    onEvent({ type: 'accepted', data: chat([{ id: 'u1', role: 'user', request_id: body.request_id, content: body.content, status: 'pending' }]) })
    return new Promise(resolve => { complete = () => resolve(reply(body)) })
  })
  await view()
  await wrapper.get('textarea').setValue('流式问题')
  await wrapper.get('form').trigger('submit')
  await flushPromises()
  const requestId = conversationsApi.send.mock.calls[0][1].request_id
  expect(wrapper.get('textarea').element.value).toBe('')
  receive({ type: 'delta', data: { request_id: requestId, text: '第一段' } })
  await flushPromises()
  expect(wrapper.get('.chat-messages').text()).toContain('第一段')
  expect(wrapper.get('textarea').attributes('disabled')).toBeDefined()
  receive({ type: 'delta', data: { request_id: requestId, text: '第二段' } })
  await flushPromises()
  expect(wrapper.get('.chat-messages').text()).toContain('第一段第二段')
  complete()
  await flushPromises()
  expect(wrapper.get('textarea').attributes('disabled')).toBeUndefined()
})

it('retries an interrupted partial assistant reply using its original user message', async () => {
  route.query = { conversation: 'c1' }
  conversationsApi.get.mockResolvedValue(chat([
    { id: 'user', role: 'user', request_id: 'retry-id', content: '原问题', model_name: 'model', agent_id: null, status: 'failed' },
    { id: 'partial', role: 'assistant', request_id: 'retry-id', content: '半段回复', status: 'failed', error_message: '中断' },
  ]))
  await view()
  await wrapper.findAll('button').find(button => button.text() === '重试此消息').trigger('click')
  await flushPromises()
  expect(conversationsApi.send).toHaveBeenCalledWith('c1', expect.objectContaining({ content: '原问题', request_id: 'retry-id' }), expect.any(Function), expect.any(AbortSignal))
})

it.each(['running', 'waiting_human', 'failed'])('keeps generated results locked while the task is %s', async (status) => {
  route.query = { conversation: 'c1' }
  conversationsApi.get.mockResolvedValue(chat([{ id: 'task-message', role: 'assistant', content: '正在分析', task: {
    id: 'task1', status, current_stage: 'report_generation', stage_results: [
      { id: 'list', stage_code: 'risk_rating', sequence_no: 1, data_json: { ratings: [{ name: '企业' }] } },
      { id: 'report', stage_code: 'report_generation', sequence_no: 2, content_markdown: '# 已保存报告' },
    ],
  } }]))
  await view()
  for (const label of ['排查名单', '分析报告', '下载报告']) {
    expect(wrapper.findAll('button').find(button => button.text() === label).attributes('disabled')).toBeDefined()
  }
  const execution = wrapper.findAll('button').find(button => button.text() === '执行阶段')
  expect(execution.attributes('disabled')).toBeUndefined()
  expect(execution.attributes('aria-pressed')).toBe('true')
})

it.each([
  { name: 'missing results', stages: [], screening: false, report: false },
  { name: 'an explicit empty list', stages: [{ id: 'list', stage_code: 'risk_rating', sequence_no: 1, data_json: { ratings: [] } }], screening: true, report: false },
  { name: 'a report without a list', stages: [{ id: 'report', stage_code: 'report_generation', sequence_no: 1, content_markdown: '# 完整报告' }], screening: false, report: true },
])('enables only available outputs after success: $name', async ({ stages, screening, report }) => {
  route.query = { conversation: 'c1' }
  conversationsApi.get.mockResolvedValue(chat([{ id: 'task-message', role: 'assistant', content: '分析完成', task: {
    id: 'task1', status: 'succeeded', output_text: '   ', stage_results: stages,
  } }]))
  await view()
  const enabled = label => wrapper.findAll('button').find(button => button.text() === label).attributes('disabled') === undefined
  expect(enabled('排查名单')).toBe(screening)
  expect(enabled('分析报告')).toBe(report)
  expect(enabled('下载报告')).toBe(report)
})
