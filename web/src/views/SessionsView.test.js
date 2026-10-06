import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { reactive } from 'vue'
import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest'
import SessionsView from './SessionsView.vue'
import { agentsApi } from '../api/modules/agents'
import { sessionsApi } from '../api/modules/sessions'
import { ApiError } from '../api/client'
import { useSessionStore } from '../stores/session'
import fixture from '../test/fixtures/customer-relation-v1.json'
import { modelsApi } from '../api/modules/models'
vi.mock('../api/modules/agents', () => ({ agentsApi: { list: vi.fn() } }))
vi.mock('../api/modules/sessions', () => ({ sessionsApi: { list: vi.fn(), create: vi.fn(), respond: vi.fn() } }))
vi.mock('../api/modules/models', () => ({ modelsApi: { list: vi.fn() } }))
vi.mock('../composables/useSessionPolling', () => ({ useSessionPolling: () => ({ pollingError: '' }) }))
const { testRoute } = vi.hoisted(() => ({ testRoute: { value: null } }))
vi.mock('vue-router', async (importOriginal) => ({ ...(await importOriginal()), useRoute: () => testRoute.value }))
const mountView = () => mount(SessionsView, { global: {
  plugins: [createPinia()], stubs: { RouterLink: RouterLinkStub, AppShell: { template: '<div><slot /></div>' } },
} })
beforeEach(() => {
  vi.clearAllMocks()
  testRoute.value = reactive({ query: {} })
  agentsApi.list.mockResolvedValue([{ id: 'agent', name: '助手', model_name: 'model-a' }])
  sessionsApi.list.mockResolvedValue([])
  modelsApi.list.mockResolvedValue({ default_model: 'model-a', models: ['model-a', 'model-b'] })
})
describe('task model choice', () => {
  it('submits selected model and shows the pinned model on the created session', async () => {
    sessionsApi.create.mockResolvedValue({ id: 'session', status: 'succeeded', model_name: 'model-b',
      input_text: 'news', messages: [], stage_results: [], events: [] })
    const wrapper = mountView()
    await flushPromises()
    await wrapper.findAll('button').find(button => button.text() === '任务详情').trigger('click')
    const selectors = wrapper.findAll('select')
    expect(selectors[1].findAll('option').map(item => item.text())).toContain('model-b')
    await selectors[1].setValue('model-b')
    await wrapper.find('textarea').setValue('news')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(sessionsApi.create).toHaveBeenCalledWith({ agent_id: 'agent', input_text: 'news', model_name: 'model-b' })
    expect(wrapper.text()).toContain('分析模型：model-b')
    wrapper.unmount()
  })
  it('uses gateway default when Agent model is unavailable and disables creation on catalogue failure', async () => {
    agentsApi.list.mockResolvedValue([{ id: 'agent', name: '助手', model_name: 'retired' }])
    const wrapper = mountView()
    await flushPromises()
    expect(wrapper.findAll('select')[1].element.value).toBe('model-a')
    wrapper.unmount()
    modelsApi.list.mockRejectedValue(new Error('模型列表不可用'))
    const failed = mountView()
    await flushPromises()
    expect(failed.find('form button').attributes('disabled')).toBeDefined()
    expect(failed.text()).toContain('模型列表不可用')
    failed.unmount()
  })
})

it('starts in history, opens selected task details and responds to history navigation', async () => {
  sessionsApi.list.mockResolvedValue([{ id: 's1', title: '历史分析', status: 'succeeded', current_stage: null, input_text: 'news', output_text: '分析结果' }])
  const wrapper = mountView()
  await flushPromises()
  const historyTab = () => wrapper.findAll('button').find(button => button.text().startsWith('历史记录'))
  expect(historyTab().attributes('aria-pressed')).toBe('true')
  expect(wrapper.find('.history-row').text()).toContain('历史分析')
  expect(wrapper.find('.run-layout').isVisible()).toBe(false)
  await wrapper.find('.history-row').trigger('click')
  expect(wrapper.findAll('button').find(button => button.text() === '任务详情').attributes('aria-pressed')).toBe('true')
  expect(wrapper.find('.final-output').text()).toContain('分析结果')
  testRoute.value.query = { view: 'history', conversation: 'c1' }
  await flushPromises()
  expect(historyTab().attributes('aria-pressed')).toBe('true')
  expect(wrapper.findComponent(RouterLinkStub).props('to')).toEqual({ path: '/runs', query: { conversation: 'c1' } })
  wrapper.unmount()
})

afterEach(() => vi.restoreAllMocks())
describe('human review submission lifecycle', () => {
  it('keeps the pending review after 422 and resumes after a corrected resubmission', async () => {
    const pending = {
      id: 's1', agent_id: 'a1', title: 'Review', status: 'waiting_human', current_stage: null,
      input_text: 'Review', output_text: null, started_at: null, finished_at: null,
      created_at: '', updated_at: '', last_run_error: null, messages: [], stage_results: [],
      pending_interaction: { id: 'i1', session_id: 's1', run_id: 'r1', status: 'pending',
        request_json: fixture.request, response_json: null, created_at: '', responded_at: null },
    }
    vi.spyOn(agentsApi, 'list').mockResolvedValue([])
    vi.spyOn(sessionsApi, 'list').mockResolvedValue([pending])
    const respond = vi.spyOn(sessionsApi, 'respond')
      .mockRejectedValueOnce(new ApiError('response.comment invalid', 422, { code: 'invalid_human_interaction_response' }))
      .mockResolvedValueOnce({ ...pending, status: 'running', pending_interaction: null })
    const pinia = createPinia()
    useSessionStore(pinia).upsert(pending)
    useSessionStore(pinia).selectedId = 's1'
    const wrapper = mount(SessionsView, { global: { plugins: [pinia], stubs: { RouterLink: true } } })
    await flushPromises()
    expect(useSessionStore(pinia).selectedId).toBeNull()
    expect(wrapper.find('.result-heading').exists()).toBe(false)
    await wrapper.findAll('button').find(button => button.text().startsWith('历史记录')).trigger('click')
    await wrapper.find('.history-row').trigger('click')
    expect(useSessionStore(pinia).selectedId).toBe('s1')
    await wrapper.find('.company-list input[type=checkbox]').setValue(false)
    await wrapper.find('.human-review textarea[rows="3"]').setValue('审核意见')
    await wrapper.find('.review-actions button').trigger('click')
    await flushPromises()
    expect(wrapper.find('.human-review [role=alert]').text()).toContain('已填写内容已保留')
    expect(useSessionStore(pinia).selected?.pending_interaction?.id).toBe('i1')
    expect(wrapper.find('.company-list input[type=checkbox]').element.checked).toBe(false)
    expect(wrapper.find('.human-review textarea[rows="3"]').element.value).toBe('审核意见')
    await wrapper.find('.human-review textarea[rows="3"]').setValue('修改后的意见')
    await wrapper.find('.review-actions button').trigger('click')
    await flushPromises()
    expect(respond).toHaveBeenLastCalledWith('s1', 'i1', expect.objectContaining({ schema_version: 1, action: 'amended', comment: '修改后的意见' }))
    expect(useSessionStore(pinia).selected?.status).toBe('running')
    expect(wrapper.find('.human-review').exists()).toBe(false)
    wrapper.unmount()
  })
})

it('shows one canonical stage report and retains distinct completion and prior messages', async () => {
  sessionsApi.list.mockResolvedValue([{ id: 'report', title: '报告任务', status: 'succeeded', current_stage: 'report_generation', input_text: 'news',
    output_text: '简短完成回复', stage_results: [{ id: 'stage', stage_code: 'report_generation', content_markdown: '完整风险报告', sequence_no: 5 }],
    messages: [{ id: 'm1', role: 'assistant', content: '简短完成回复' }, { id: 'm2', role: 'assistant', content: '之前的阶段回复' }],
    events: [{ id: 'e1', run_id: 'run', event_type: 'TEXT_BLOCK_DELTA', payload_json: { reply_id: 'r', block_id: 'b', text: '简短完成回复' } }] }])
  const wrapper = mountView()
  await flushPromises()
  await wrapper.findAll('button').find(button => button.text().startsWith('历史记录')).trigger('click')
  await wrapper.find('.history-row').trigger('click')
  expect(wrapper.text().split('完整风险报告')).toHaveLength(2)
  expect(wrapper.text().split('简短完成回复')).toHaveLength(2)
  expect(wrapper.find('.completion-reply').attributes('open')).toBeUndefined()
  expect(wrapper.find('.message-list').text()).toContain('之前的阶段回复')
  expect(wrapper.find('.stage-result').exists()).toBe(false)
  wrapper.unmount()
})
