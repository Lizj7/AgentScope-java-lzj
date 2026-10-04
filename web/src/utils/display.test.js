import { describe, expect, it } from 'vitest'
import { formatTime, isLegacyMcpSnapshotError, latestPublishedVersion, latestStageResults, workflowErrorText, } from './display'
describe('display helpers', () => {
  it('treats timezone-less values as UTC', () => {
    expect(formatTime('2026-01-01T00:00:00')).toContain('08:00:00')
  })
  it('selects the explicit latest published version first', () => {
    const skill = {
      latest_version_id: 'v1',
      versions: [
        { id: 'v1', status: 'published' },
        { id: 'v2', status: 'draft' },
      ],
    }
    expect(latestPublishedVersion(skill)?.id).toBe('v1')
  })
  it('keeps the last result for each stage', () => {
    const items = [
      { id: '1', stage_code: 'a', sequence_no: 1 },
      { id: '2', stage_code: 'a', sequence_no: 2 },
      { id: '3', stage_code: 'b', sequence_no: 3 },
    ]
    expect(latestStageResults(items).map((item) => item.id)).toEqual(['2', '3'])
  })
  it('describes premature completion clearly', () => {
    expect(workflowErrorText('{"code":"premature_completion"}')).toContain('工作流守卫')
  })
  it('marks legacy Python MCP snapshots as incompatible', () => {
    const error = 'Unsupported MCP placeholder {python}; business MCP servers must use Java'
    expect(isLegacyMcpSnapshotError(error)).toBe(true)
    expect(workflowErrorText(error)).toContain('旧版 Python MCP 配置')
  })
})
