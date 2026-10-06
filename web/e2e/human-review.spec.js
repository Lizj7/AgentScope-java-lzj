import { expect, test } from '@playwright/test'
import fixture from '../src/test/fixtures/customer-relation-v1.json' with { type: 'json' }
test('v1 review survives a 422 and resumes after resubmission', async ({ page }) => {
  const pending = {
    id: 's1', agent_id: 'a1', title: '关系审核', status: 'waiting_human', current_stage: null,
    input_text: '审核客户关系', output_text: null, started_at: null, finished_at: null,
    created_at: '', updated_at: '', last_run_error: null, messages: [], stage_results: [],
    pending_interaction: {
      id: 'i1', session_id: 's1', run_id: 'r1', status: 'pending', request_json: fixture.request,
      response_json: null, created_at: '', responded_at: null,
    },
  }
  const resumed = { ...pending, status: 'running', pending_interaction: null }
  const submissions = []
  let current = pending
  await page.route('**/api/v1/**', async (route) => {
    const path = new URL(route.request().url()).pathname
    if (path.endsWith('/models')) return route.fulfill({ contentType: 'application/json', body: JSON.stringify({ default_model: 'model', models: ['model'] }) })
    const fulfill = (body, status = 200) => route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) })
    if (path.endsWith('/respond')) {
      submissions.push(route.request().postDataJSON())
      if (submissions.length === 1)
        return fulfill({ detail: {
            code: 'invalid_human_interaction_response', message: 'response.comment invalid',
          } }, 422)
      current = resumed
      return fulfill(resumed)
    }
    if (path.endsWith('/sessions'))
      return fulfill([pending])
    if (path.endsWith('/sessions/s1'))
      return fulfill(current)
    return fulfill([])
  })
  await page.goto('/tasks')
  await page.getByRole('button', { name: /^历史记录/ }).click()
  await page.locator('.history-row').first().click()
  const review = page.locator('.human-review')
  await expect(review).toBeVisible()
  await review.locator('.company-list input[type=checkbox]').uncheck()
  await review.locator('textarea[rows="3"]').fill('审核意见')
  await review.getByRole('button', { name: '确认并继续', exact: true }).click()
  await expect(review.getByRole('alert')).toContainText('已填写内容已保留')
  await expect(review.locator('.company-list input[type=checkbox]')).not.toBeChecked()
  await expect(review.locator('textarea[rows="3"]')).toHaveValue('审核意见')
  await review.locator('textarea[rows="3"]').fill('排除同业')
  await review.getByRole('button', { name: '排除全部 / 跳过', exact: true }).click()
  await expect(review).toHaveCount(0)
  expect(submissions[1]).toEqual({ response: fixture.response })
})
