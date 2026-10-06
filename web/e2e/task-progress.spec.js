import { expect, test } from '@playwright/test'
import fixture from '../src/test/fixtures/customer-relation-v1.json' with { type: 'json' }

test('review resumes live output and history has a separate view', async ({ page }) => {
  const pending = {
    id: 's1', agent_id: 'a1', title: '客户风险分析', status: 'waiting_human', current_stage: 'entity_resolution',
    input_text: '分析客户风险', output_text: null, created_at: '2026-10-04T12:00:00', updated_at: '2026-10-04T12:00:00',
    last_run_error: null, messages: [], events: [], stage_results: [{
      id: 'stage1', stage_code: 'entity_resolution', stage_name: '主体定位', status: 'succeeded',
      content_markdown: '已确认客户名单。', summary: '已完成主体定位', data_json: {},
    }],
    pending_interaction: { id: 'i1', request_json: fixture.request },
  }
  const historical = { ...pending, id: 's2', title: '昨日任务', status: 'succeeded', pending_interaction: null }
  let current = pending
  const event = (id, text) => ({ id, run_id: 'r2', event_type: 'TEXT_BLOCK_DELTA', payload_json: { reply_id: 'reply', block_id: 'b1', text } })
  await page.route('**/api/v1/**', async (route) => {
    const path = new URL(route.request().url()).pathname
    if (path.endsWith('/models')) return route.fulfill({ contentType: 'application/json', body: JSON.stringify({ default_model: 'model', models: ['model'] }) })
    let value = []
    if (path.endsWith('/sessions')) value = [pending, historical]
    else if (path.endsWith('/respond')) {
      current = { ...pending, status: 'running', current_stage: 'risk_propagation', pending_interaction: null }
      value = current
    }
    else if (path.endsWith('/sessions/s1')) value = current
    else if (path.endsWith('/sessions/s2')) value = historical
    await route.fulfill({ contentType: 'application/json', body: JSON.stringify(value) })
  })
  await page.goto('/tasks')
  await page.getByRole('button', { name: /^历史记录/ }).click()
  await page.locator('.history-row').first().click()
  await expect(page.getByRole('navigation', { name: '主导航' }).getByText('总览')).toHaveCount(0)
  await expect(page.getByRole('navigation', { name: '主导航' }).getByText('客户关系')).toHaveCount(0)
  await expect(page.locator('.history-panel')).toHaveCount(0)
  await page.getByRole('button', { name: '确认并继续', exact: true }).click()
  await expect(page.locator('.run-progress')).toBeVisible()
  current = { ...current, events: [event('e1', '正在检查关联企业风险。')] }
  await expect(page.locator('.run-progress')).toContainText('正在检查关联企业风险。')
  current = { ...current, events: [...current.events, event('e2', '发现新增风险证据。')] }
  await expect(page.locator('.run-progress')).toContainText('正在检查关联企业风险。发现新增风险证据。')
  await expect(page.locator('.result-heading .status-badge')).toHaveText('running')
  await page.evaluate(() => window.scrollTo(0, 0))
  await page.screenshot({ path: '/tmp/agentscope-tasks-current.png', fullPage: true })
  await page.getByRole('button', { name: '历史记录 · 2', exact: true }).click()
  await expect(page.locator('.history-panel')).toBeVisible()
  await expect(page.locator('.run-layout')).toBeHidden()
  await page.screenshot({ path: '/tmp/agentscope-tasks-history.png', fullPage: true })
  await page.locator('.history-row').filter({ hasText: '昨日任务' }).click()
  await expect(page.locator('.result-heading')).toContainText('昨日任务')
  await expect(page.locator('.history-panel')).toHaveCount(0)
  await page.getByRole('button', { name: '历史记录 · 2', exact: true }).click()
  await page.locator('.history-row').filter({ hasText: '客户风险分析' }).click()
  await expect(page.locator('.run-progress')).toContainText('发现新增风险证据。')
  current = { ...current, status: 'succeeded', output_text: '风险分析完成。' }
  await expect(page.locator('.result-heading .status-badge')).toHaveText('succeeded')
  await expect(page.locator('.stream-wait')).toHaveCount(0)
  await expect(page.locator('.final-output')).toContainText('风险分析完成。')
})
