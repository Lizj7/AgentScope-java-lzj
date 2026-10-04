import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import HumanReviewPanel from './HumanReviewPanel.vue'
import fixture from '../../test/fixtures/customer-relation-v1.json'
export const interaction = (id = 'i1') => ({
  id, session_id: 's1', run_id: 'r1', status: 'pending', request_json: structuredClone(fixture.request),
  response_json: null, created_at: '', responded_at: null,
})
const button = (wrapper, text) => wrapper.findAll('button').find((item) => item.text() === text)
describe('human review panel', () => {
  it('preserves edits, subject choice, exclusions and comment through busy/error and same-id refresh', async () => {
    const initial = interaction()
    initial.request_json.data = { ...fixture.request.data, subject_candidates: [
        ...fixture.request.data.subject_candidates,
        { customer_code: 'C', customer_name: '另一主体', candidate_type: 'subject', description: '' },
      ] }
    const wrapper = mount(HumanReviewPanel, { props: { interaction: initial, busy: false } })
    await wrapper.findAll('input[type=radio]')[1].setValue(true)
    await wrapper.find('.company-list input[type=checkbox]').setValue(false)
    await wrapper.find('.company-list input[placeholder="企业名称"]').setValue('修改后的企业')
    await wrapper.find('.company-list input[placeholder="客户编码"]').setValue('B2')
    await wrapper.find('textarea[rows="3"]').setValue('保留意见')
    await button(wrapper, '确认并继续').trigger('click')
    await wrapper.setProps({ busy: true })
    expect(button(wrapper, '确认并继续').attributes('disabled')).toBeDefined()
    await wrapper.setProps({ busy: false, validationError: '422 校验失败', interaction: structuredClone(initial) })
    expect(wrapper.find('[role=alert]').text()).toBe('422 校验失败')
    expect(wrapper.find('.company-list input[placeholder="企业名称"]').element.value).toBe('修改后的企业')
    expect(wrapper.find('textarea[rows="3"]').element.value).toBe('保留意见')
    await button(wrapper, '确认并继续').trigger('click')
    const submissions = wrapper.emitted('submit')
    expect(submissions[1]).toEqual(submissions[0])
    expect(submissions[1][0]).toMatchObject({ action: 'amended', confirmed_data: {
        confirmed_subject: { customer_code: 'C' }, related_companies: [],
        excluded_companies: [{ customer_code: 'B2', customer_name: '修改后的企业' }],
      } })
    await wrapper.setProps({ interaction: interaction('i2'), validationError: undefined })
    expect(wrapper.find('textarea[rows="3"]').element.value).toBe('')
    wrapper.unmount()
  })
  it('normalizes advanced JSON into the same response contract and retains invalid JSON', async () => {
    const wrapper = mount(HumanReviewPanel, { props: { interaction: interaction(), busy: false } })
    await button(wrapper, 'JSON 高级编辑').trigger('click')
    await wrapper.find('.code-input').setValue('{bad')
    await button(wrapper, '确认并继续').trigger('click')
    expect(wrapper.emitted('submit')).toBeUndefined()
    expect(wrapper.find('.code-input').element.value).toBe('{bad')
    await wrapper.find('.code-input').setValue(JSON.stringify({
      subject_candidates: [{ code: 'A', name: '主体', extra: 'drop' }],
      related_companies: [{ code: 'B', name: '同业' }],
      relation_candidates: [], prompt: 'display only',
    }))
    await button(wrapper, '确认并继续').trigger('click')
    const response = wrapper.emitted('submit')[0][0]
    expect(response).toMatchObject({ schema_version: 1, action: 'amended' })
    expect(response.confirmed_data).not.toHaveProperty('prompt')
    expect(response.confirmed_data.confirmed_subject).toEqual({ customer_code: 'A', customer_name: '主体', candidate_type: 'subject', description: '' })
    wrapper.unmount()
  })
  it('retries a blocked review without requiring a subject', async () => {
    const initial = interaction()
    initial.request_json.data = { stage_blocked: true, tool_errors: [] }
    const wrapper = mount(HumanReviewPanel, { props: { interaction: initial, busy: false } })
    await button(wrapper, '数据源修复后重试').trigger('click')
    expect(wrapper.emitted('submit')[0][0]).toEqual({ schema_version: 1, action: 'retry', comment: '' })
    wrapper.unmount()
  })
  it('shows evidence gaps without a tool-failure banner or repair retry button', () => {
    const initial = interaction()
    initial.request_json.data.stage_blocked = true
    initial.request_json.data.tool_errors = [{
      tool: 'get_relation_path', message: 'HANGZHOU_BANK -> EVERGRANDE 深度4内未找到关系路径',
    }]
    const wrapper = mount(HumanReviewPanel, { props: { interaction: initial, busy: false } })
    expect(wrapper.find('.evidence-gap').text()).toContain('不能据此判断客户无风险')
    expect(wrapper.find('.blocked-review').exists()).toBe(false)
    expect(button(wrapper, '数据源修复后重试')).toBeUndefined()
    expect(button(wrapper, '确认并继续')).toBeDefined()
    wrapper.unmount()
  })

})
