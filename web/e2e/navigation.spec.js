import { expect, test } from '@playwright/test'
const json = (body) => ({
  status: 200,
  contentType: 'application/json',
  body: JSON.stringify(body),
})
test.beforeEach(async ({ page }) => {
  await page.route('**/api/v1/**', async (route) => {
    const path = new URL(route.request().url()).pathname
    if (path.endsWith('/health'))
      return route.fulfill(json({ status: 'ok', database: 'agentscope_platform', deepseek_configured: true }))
    if (path.endsWith('/customer-relations'))
      return route.fulfill(json([]))
    if (path.endsWith('/skill-builder/sessions'))
      return route.fulfill(json([]))
    if (path.endsWith('/mcp-servers'))
      return route.fulfill(json([]))
    if (path.endsWith('/skills'))
      return route.fulfill(json([]))
    if (path.endsWith('/agents'))
      return route.fulfill(json([]))
    if (path.endsWith('/models'))
      return route.fulfill(json({ default_model: 'model', models: ['model'] }))
    if (path.endsWith('/conversations'))
      return route.fulfill(json([]))
    if (path.endsWith('/sessions'))
      return route.fulfill(json([]))
    return route.fulfill(json({}))
  })
})
for (const [path, heading] of [
  ['/', '智能体任务'],
  ['/overview', '智能体开发控制台'],
  ['/skills', 'SKILL 工作台'],
  ['/mcps', 'MCP 管理'],
  ['/agents', '智能体编排'],
  ['/runs', '智能体任务'],
  ['/tasks', '智能体任务'],
  ['/relations', '客户关系'],
]) {
  test(`${path} renders ${heading}`, async ({ page }) => {
    await page.goto(path)
    await expect(page.getByRole('heading', { level: 1, name: heading })).toBeVisible()
  })
}
