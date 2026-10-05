import { mount, flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import SkillQuickPanel from './SkillQuickPanel.vue'
import { skillsApi } from '../../api/modules/skills'
vi.mock('../../api/modules/skills', () => ({ skillsApi: { delete: vi.fn(), deleteVersion: vi.fn() } }))
const versions = [1, 2].map(number => ({ id: `v${number}`, version_no: number, status: 'published', markdown: `version ${number}`, assets: [] }))
const skill = { id: 's1', display_name: '测试能力', skill_type: 'capability', versions, latest_version_id: 'v2', mcp_requirements: [] }
const create = () => mount(SkillQuickPanel, { props: { skills: [skill], selectedId: 's1', servers: [] } })
const button = (wrapper, name) => wrapper.findAll('button').find(item => item.text() === name)
beforeEach(() => vi.clearAllMocks())
describe('skill deletion controls', () => {
  it('confirms version deletion, refreshes history and selects a remaining version', async () => {
    skillsApi.deleteVersion.mockResolvedValue(undefined)
    const wrapper = create()
    await button(wrapper, '删除所选版本').trigger('click')
    expect(skillsApi.deleteVersion).not.toHaveBeenCalled()
    expect(wrapper.find('[role=alertdialog]').text()).toContain('v2')
    await button(wrapper, '取消').trigger('click')
    expect(wrapper.find('[role=alertdialog]').exists()).toBe(false)
    await button(wrapper, '删除所选版本').trigger('click')
    await button(wrapper, '确认删除').trigger('click')
    await flushPromises()
    expect(skillsApi.deleteVersion).toHaveBeenCalledWith('s1', 'v2')
    expect(wrapper.emitted('changed')).toEqual([['s1']])
    await wrapper.setProps({ skills: [{ ...skill, versions: [versions[0]], latest_version_id: 'v1' }] })
    expect(wrapper.find('textarea').element.value).toBe('version 1')
  })
  it('keeps state after a binding conflict and clears selection only on successful full deletion', async () => {
    skillsApi.delete.mockRejectedValueOnce(new Error('请先解除绑定：分析助手')).mockResolvedValueOnce(undefined)
    const wrapper = create()
    await button(wrapper, '删除 SKILL').trigger('click')
    await button(wrapper, '确认删除').trigger('click')
    await flushPromises()
    expect(wrapper.find('[role=alert]').text()).toContain('分析助手')
    expect(wrapper.emitted('changed')).toBeUndefined()
    expect(wrapper.find('textarea').element.value).toBe('version 2')
    await button(wrapper, '确认删除').trigger('click')
    await flushPromises()
    expect(skillsApi.delete).toHaveBeenCalledWith('s1')
    expect(wrapper.emitted('update:selectedId')).toEqual([[null]])
    expect(wrapper.emitted('changed')).toEqual([[null]])
  })
})
