import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, describe, expect, it, vi } from 'vitest'
import SessionsView from './SessionsView.vue'
import { sessionsApi } from '../api/modules/sessions'
import { agentsApi } from '../api/modules/agents'
import { ApiError } from '../api/client'
import { useSessionStore } from '../stores/session'
import fixture from '../test/fixtures/customer-relation-v1.json'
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
    const wrapper = mount(SessionsView, { global: { plugins: [pinia], stubs: { RouterLink: true } } })
    await flushPromises()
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
