import { expect, test } from '@playwright/test'
const sessionIds = (process.env.HUMAN_REVIEW_SESSION_IDS || '').split(',')
const sessionTitles = (process.env.HUMAN_REVIEW_SESSION_TITLES || '').split(',')
const api = process.env.VITE_API_PROXY_TARGET
test.beforeEach(() => {
  test.skip(!api || sessionIds.length !== 3, 'Run through HumanReviewTidbMcpIntegrationTest to provision TiDB sessions')
})
async function selectReview(page, index) {
  await page.goto('/tasks')
  await page.getByRole('button', { name: /^历史记录/ }).click()
  await page.locator('.history-row').filter({ has: page.getByText(sessionTitles[index], { exact: true }) }).click()
  const review = page.locator('.human-review')
  await expect(review).toBeVisible()
  return review
}
test('real Java 422 keeps the TiDB interaction pending and preserves the Vue draft', async ({ page, request }) => {
  const review = await selectReview(page, 0)
  await review.locator('.company-list input[type=checkbox]').first().uncheck()
  await review.locator('.company-list input[placeholder="企业名称"]').first().fill('联调修改后的企业')
  await review.locator('textarea[rows="3"]').fill('联调审核意见')
  const endpoint = `/api/v1/sessions/${sessionIds[0]}/interactions/`
  // Inject one invalid action while forwarding the request to the real Java normalizer.
  await page.route(`**${endpoint}*/respond`, async (route) => {
    const body = route.request().postDataJSON()
    body.response.action = 'invalid_contract_action'
    await route.continue({ postData: JSON.stringify(body) })
    await page.unroute(`**${endpoint}*/respond`)
  })
  const validation = page.waitForResponse((response) => response.url().includes(endpoint) && response.status() === 422)
  await review.getByRole('button', { name: '确认并继续', exact: true }).click()
  expect((await validation).status()).toBe(422)
  await expect(review.getByRole('alert')).toContainText('已填写内容已保留')
  await expect(review.locator('.company-list input[type=checkbox]').first()).not.toBeChecked()
  await expect(review.locator('.company-list input[placeholder="企业名称"]').first()).toHaveValue('联调修改后的企业')
  await expect(review.locator('textarea[rows="3"]')).toHaveValue('联调审核意见')
  const persisted = await request.get(`${api}/api/v1/sessions/${sessionIds[0]}`)
  const pending = await persisted.json()
  expect(pending.status).toBe('waiting_human')
  expect(pending.pending_interaction.status).toBe('pending')
  expect(pending.pending_interaction.response_json).toBeNull()
  await review.locator('textarea[rows="3"]').fill('真实联调排除全部')
  const resumed = page.waitForResponse((response) => response.url().includes(endpoint) && response.status() === 200)
  await review.getByRole('button', { name: '排除全部 / 跳过', exact: true }).click()
  expect((await (await resumed).json()).status).toBe('running')
  await expect(review).toHaveCount(0)
  const duplicate = await request.post(`${api}${endpoint}${pending.pending_interaction.id}/respond`, {
    data: { response: { schema_version: 1, action: 'retry', comment: '' } },
  })
  expect(duplicate.status()).toBe(409)
})
test('advanced JSON review reaches the real Java normalizer and resumes', async ({ page }) => {
  const review = await selectReview(page, 1)
  await review.getByRole('button', { name: 'JSON 高级编辑', exact: true }).click()
  const data = JSON.parse(await review.locator('.code-input').inputValue())
  data.subject_candidates[0].customer_name = '联调修改后的主体'
  data.display_only = 'must not be submitted'
  await review.locator('.code-input').fill(JSON.stringify(data))
  await review.locator('textarea[rows="3"]').fill('真实联调高级编辑')
  const resumed = page.waitForResponse((response) => response.url().includes(`/sessions/${sessionIds[1]}/interactions/`) && response.status() === 200)
  await review.getByRole('button', { name: '确认并继续', exact: true }).click()
  expect((await (await resumed).json()).pending_interaction).toBeNull()
  await expect(review).toHaveCount(0)
})
test('blocked-stage retry reaches the real API with a v1 control response', async ({ page }) => {
  const review = await selectReview(page, 2)
  await review.locator('textarea[rows="3"]').fill('真实联调重试')
  const resumed = page.waitForResponse((response) => response.url().includes(`/sessions/${sessionIds[2]}/interactions/`) && response.status() === 200)
  await review.getByRole('button', { name: '数据源修复后重试', exact: true }).click()
  expect((await (await resumed).json()).status).toBe('running')
  await expect(review).toHaveCount(0)
})
