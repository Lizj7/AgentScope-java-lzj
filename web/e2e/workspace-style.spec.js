import { expect, test } from '@playwright/test'
import fixture from '../src/test/fixtures/customer-relation-v1.json' with { type: 'json' }

const json = body => ({ contentType: 'application/json', body: JSON.stringify(body) })
const stage = (id, code, name, sequence, data = {}) => ({ id, stage_code: code, stage_name: name, sequence_no: sequence,
  status: 'succeeded', summary: `${name}已完成，结果已保存。`, content_markdown: `${name}结果已保存，可查看结构化数据。`,
  data_json: data, created_at: '2026-10-14T00:00:00Z' })
const rows = [
  { customer_name: '模拟能源集团', customer_code: 'DEMO-001', industry: '能源行业', risk_level: 'low', exposure_amount: 0, currency: 'CNY', assessment_date: '2026-10-14', risk_reasons: ['存在已确认的供应链关系'], recommendations: ['持续跟踪企业经营与现金流变化'], is_simulated: true },
  { customer_name: '模拟建设有限公司', customer_code: 'DEMO-002', industry: '建筑行业', risk_level: 'high', exposure_amount: '1200000.00', currency: 'CNY', assessment_date: '2026-10-14', risk_reasons: ['模拟资金压力情景', '存在关联企业传导路径'], recommendations: ['核实敞口数据与担保关系', '关注融资与还款进展'], is_simulated: true },
  { customer_name: '模拟供应链有限公司', customer_code: 'DEMO-003', industry: '物流行业', risk_level: 'medium', risk_reasons: ['模拟上下游业务影响'], recommendations: ['跟踪应收账款变化'], is_simulated: true },
  { customer_name: '模拟商业集团', customer_code: 'DEMO-004', industry: '商业服务', is_simulated: true },
]
const pending = {
  id: 'task-style', title: '企业舆情风险排查', status: 'waiting_human', current_stage: 'entity_resolution', model_name: 'deepseek-flash',
  stage_results: [stage('s1', 'event_understanding', '事件理解', 1)], events: [],
  pending_interaction: { id: 'review-style', request_json: { ...fixture.request, title: '确认风险排查范围', instruction: '取消勾选可排除误关联主体。', data: { ...fixture.request.data,
    subject_candidates: [{ customer_code: 'A', customer_name: '模拟能源集团', candidate_type: 'subject' }],
    related_companies: rows.slice(1).map((row, index) => ({ customer_code: row.customer_code, customer_name: row.customer_name, description: ['上游供应商', '供应链企业', '关联企业'][index], candidate_type: 'related' })),
    relation_candidates: rows.slice(1).map((row, index) => ({ source_customer_code: 'A', source_customer_name: '模拟能源集团', target_customer_code: row.customer_code, target_customer_name: row.customer_name, relation_type: 'SUPPLIER_TO', confidence: [0.9, 0.8, 0.7][index], evidence: '模拟数据' })),
  } } },
}
const conversation = task => ({ id: 'style-chat', title: '企业舆情风险排查', model_name: 'deepseek-flash', status: 'idle', messages: [
  { id: 'user', role: 'user', content: '请分析这则企业舆情事件的风险影响。', agent_id: 'agent', status: 'succeeded' },
  { id: 'assistant', role: 'assistant', content: '已完成事件理解，正在确认关联企业的排查范围。', task_session_id: task.id, status: 'succeeded', task },
] })
async function mock(page, getConversation, onRespond) {
  await page.route('**/api/v1/**', route => {
    const path = new URL(route.request().url()).pathname
    if (path.endsWith('/models')) return route.fulfill(json({ default_model: 'deepseek-flash', models: ['deepseek-flash', 'deepseek-chat'] }))
    if (path.endsWith('/agents')) return route.fulfill(json([{ id: 'agent', name: '舆情分析助手', description: '分析企业舆情与风险传导' }]))
    if (path.endsWith('/conversations')) return route.fulfill(json([{ id: 'style-chat', title: '企业舆情风险排查' }, { id: 'other', title: '供应链行业分析' }]))
    if (path.endsWith('/conversations/style-chat')) return route.fulfill(json(getConversation()))
    if (path.endsWith('/respond') && onRespond) return onRespond(route)
    return route.fulfill(json([]))
  })
}
test('matches the empty workspace and keeps navigation, history search and examples usable', async ({ page }) => {
  await page.setViewportSize({ width: 1920, height: 1080 })
  await mock(page, () => null)
  await page.goto('/runs')
  await expect(page.getByRole('heading', { name: '有什么可以帮你？' })).toBeVisible()
  await expect(page.getByRole('navigation', { name: '主导航' }).getByRole('link')).toHaveCount(6)
  await page.screenshot({ path: '/tmp/agentscope-ui-empty.png' })
  await page.getByRole('textbox', { name: '搜索聊天历史' }).fill('供应链')
  await expect(page.locator('.chat-history-item')).toHaveCount(1)
  await expect(page.locator('.chat-history-item')).toHaveText('供应链行业分析')
  await page.getByRole('button', { name: /分析一则舆情事件/ }).click()
  await expect(page.getByRole('textbox', { name: '消息内容' })).toHaveValue('分析一则舆情事件的潜在风险')
  await page.getByRole('button', { name: '收起导航' }).click()
  await expect(page.locator('.app-shell')).toHaveClass(/sidebar-collapsed/)
  await page.getByRole('button', { name: '展开导航' }).click()
  await page.setViewportSize({ width: 390, height: 844 })
  await expect(page.getByRole('button', { name: '展开导航' })).toBeVisible()
  await expect(page.getByRole('textbox', { name: '消息内容' })).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
  expect(await page.locator('.chat-composer').evaluate(element => element.getBoundingClientRect().bottom <= innerHeight)).toBe(true)
  await page.screenshot({ path: '/tmp/agentscope-ui-empty-mobile.png' })
})
test('compact review preserves exclusions through advanced editing and rejected submission', async ({ page }) => {
  await page.setViewportSize({ width: 1920, height: 1080 })
  const submitted = []
  let current = conversation(pending)
  await mock(page, () => current, route => {
    submitted.push(route.request().postDataJSON())
    if (submitted.length === 1) return route.fulfill({ status: 422, ...json({ detail: '请核对审核意见' }) })
    current = conversation({ ...pending, status: 'running', pending_interaction: null, current_stage: 'risk_propagation' })
    return route.fulfill(json(current.messages.at(-1).task))
  })
  await page.goto('/runs?conversation=style-chat')
  await expect(page.getByRole('complementary', { name: '任务进程' })).toContainText('等待人工确认')
  await page.screenshot({ path: '/tmp/agentscope-ui-review.png' })
  const review = page.locator('.human-review')
  await review.locator('.company-list input[type=checkbox]').first().uncheck()
  await expect(page.getByRole('button', { name: '分析报告', exact: true })).toBeDisabled()
  await expect(page.getByRole('button', { name: '排查名单', exact: true })).toBeDisabled()
  await expect(page.getByRole('button', { name: '执行阶段', exact: true })).toHaveAttribute('aria-pressed', 'true')
  await expect(review.locator('.company-list input[type=checkbox]').first()).not.toBeChecked()
  await review.getByRole('button', { name: '高级编辑', exact: true }).click()
  await expect(review.locator('.company-list input[type=checkbox]').first()).not.toBeChecked()
  await review.locator('textarea[rows="3"]').fill('已核对模拟来源')
  await review.getByRole('button', { name: '收起高级编辑' }).click()
  await review.getByRole('button', { name: '确认并继续', exact: true }).click()
  await expect(review.getByRole('alert')).toContainText('已填写内容已保留')
  await expect(review.locator('.company-list input[type=checkbox]').first()).not.toBeChecked()
  await review.getByRole('button', { name: '确认并继续', exact: true }).click()
  await expect(review).toHaveCount(0)
  expect(submitted[1].response.confirmed_data.excluded_companies[0].customer_code).toBe('DEMO-002')
  expect(submitted[1].response.confirmed_data.accept_simulated_data).toBe(true)
  expect(submitted[1].response.comment).toBe('已核对模拟来源')
})
test('unlocks result views only after polling observes a successful task with completed results', async ({ page }) => {
  await page.setViewportSize({ width: 1920, height: 1080 })
  const report = stage('ready-report', 'report_generation', '报告生成', 5)
  report.content_markdown = '# 完整分析报告\n\n模拟结果已完整生成。'
  const generated = { ...pending, status: 'running', pending_interaction: null, current_stage: 'report_generation', stage_results: [
    ...pending.stage_results, stage('ready-list', 'risk_rating', '风险定级', 4, { ratings: rows, is_simulated: true }), report,
  ] }
  let current = conversation(pending)
  await mock(page, () => current)
  await page.goto('/runs?conversation=style-chat')
  const screening = page.getByRole('button', { name: '排查名单', exact: true })
  const reportTab = page.getByRole('button', { name: '分析报告', exact: true })
  const execution = page.getByRole('button', { name: '执行阶段', exact: true })
  const download = page.getByRole('button', { name: '下载报告', exact: true })
  await expect(screening).toBeDisabled()
  await expect(reportTab).toBeDisabled()
  await expect(download).toBeDisabled()
  current = conversation(generated)
  await expect(page.locator('.task-progress-title > span')).toHaveText('分析中')
  // Saved intermediate artifacts do not unlock result views while the task is still running.
  await expect(screening).toBeDisabled()
  await expect(reportTab).toBeDisabled()
  await expect(download).toBeDisabled()
  await expect(execution).toHaveAttribute('aria-pressed', 'true')
  await page.screenshot({ path: '/tmp/agentscope-ui-results-waiting.png' })
  current = conversation({ ...generated, status: 'succeeded' })
  await expect(screening).toBeEnabled()
  await expect(reportTab).toBeEnabled()
  await expect(download).toBeEnabled()
  await screening.click()
  await expect(page.locator('.screening-card')).toHaveCount(4)
  await reportTab.click()
  await expect(page.getByRole('region', { name: '分析报告' })).toContainText('完整分析报告')
})
test('shows supplied screening data, reports and downloads without inventing missing financial fields', async ({ page }) => {
  await page.setViewportSize({ width: 1920, height: 1080 })
  const report = stage('report', 'report_generation', '报告生成', 5)
  report.content_markdown = '# 企业舆情风险分析报告\n\n本报告使用模拟数据，仅用于功能演示。\n\n## 分析结论\n请核对来源后进一步分析。'
  const complete = { ...pending, status: 'succeeded', pending_interaction: null, current_stage: 'report_generation', output_text: '已完成分析。', stage_results: [
    ...pending.stage_results, stage('s2', 'entity_resolution', '关联企业定位', 2), stage('s3', 'risk_propagation', '风险传导', 3),
    stage('s4', 'custom_rating', '自定义风险评估', 4, { screening_results: rows, is_simulated: true }), report,
  ] }
  let resultTask = complete
  await mock(page, () => conversation(resultTask))
  await page.goto('/runs?conversation=style-chat')
  await page.getByRole('button', { name: '排查名单', exact: true }).click()
  await expect(page.locator('.screening-card')).toHaveCount(4)
  await expect(page.locator('.screening-card').first().locator('.exposure-value')).toHaveText('0 CNY')
  await expect(page.locator('.screening-card').last()).toContainText('未定级')
  await expect(page.locator('.screening-card').last()).toContainText('未提供')
  await expect(page.locator('.task-screening-view .simulation-banner')).toBeVisible()
  await expect(page.locator('.task-progress-panel')).toContainText('自定义风险评估')
  await page.screenshot({ path: '/tmp/agentscope-ui-screening.png' })
  await page.getByRole('button', { name: '分析报告', exact: true }).click()
  await expect(page.getByRole('region', { name: '分析报告' })).toContainText('企业舆情风险分析报告')
  const downloaded = page.waitForEvent('download')
  await page.getByRole('button', { name: '下载报告' }).click()
  expect((await downloaded).suggestedFilename()).toBe('分析报告.md')
  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByRole('button', { name: '排查名单', exact: true }).click()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
  expect(await page.locator('.chat-composer').evaluate(element => element.getBoundingClientRect().bottom <= innerHeight)).toBe(true)
  await page.screenshot({ path: '/tmp/agentscope-ui-screening-mobile.png' })
  // Existing tasks use ratings with name/code/level/reason, and may retain excluded entities.
  resultTask = { ...complete, stage_results: [...complete.stage_results, stage('legacy-list', 'custom_rating', '自定义风险评估', 6, {
    is_simulated: true, as_of_date: '2026-10-14', confidence_note: '数据存在缺口，保留评估条件。', ratings: [
      { name: '历史格式企业', code: 'LEGACY-001', level: 'high', reason: '已保存的评估原因', human_excluded: true, exposure_CNY: { drawn: 100, undrawn: 200 } },
    ],
  })] }
  await page.reload()
  await page.getByRole('button', { name: '排查名单', exact: true }).click()
  await expect(page.locator('.screening-card')).toHaveCount(1)
  await expect(page.locator('.screening-card')).toContainText('历史格式企业')
  await expect(page.locator('.screening-card')).toContainText('LEGACY-001')
  await expect(page.locator('.screening-card')).toContainText('高风险')
  await expect(page.locator('.screening-card')).toContainText('已由人工排除')
  await expect(page.locator('.screening-card')).toContainText('已保存的评估原因')
  await expect(page.locator('.screening-card .exposure-value')).toHaveText('未提供')
  await expect(page.getByRole('region', { name: '排查名单' })).toContainText('数据存在缺口')
  // An explicitly empty newer result must not revive the previous customer list.
  resultTask = { ...complete, stage_results: [...complete.stage_results, stage('new-list', 'custom_rating', '自定义风险评估', 6, { screening_results: [] })] }
  await page.reload()
  await page.getByRole('button', { name: '排查名单', exact: true }).click()
  await expect(page.locator('.screening-card')).toHaveCount(0)
  await expect(page.getByRole('region', { name: '排查名单' })).toContainText('当前阶段排查名单为空')
})
