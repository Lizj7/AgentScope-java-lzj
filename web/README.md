# 前端维护说明

前端使用 Vue 3、JavaScript、Pinia 和 Vue Router，通过 Vite 开发和构建。所有项目脚本都是 `.js`，Vue 单文件组件使用 `<script setup>`，不需要 TypeScript 编译或类型检查。

## 开发与验证

使用 Node.js 20.19+（20.x）和 pnpm 10.34.6，在 `web/` 目录执行：

```bash
pnpm install --frozen-lockfile
pnpm dev
```

开发地址为 `http://127.0.0.1:5173`。默认将 `/api` 代理到 `http://127.0.0.1:8000`。
可在本地 `.env.local` 中设置 `VITE_API_PROXY_TARGET` 指向其他 Java 服务；浏览器 API 前缀通过
`VITE_API_BASE_URL` 配置，默认 `/api/v1`。`VITE_` 变量会进入前端，不能放密码或密钥。

```bash
pnpm test       # 单元测试和组件测试
pnpm test:e2e  # 使用接口模拟的浏览器测试，需要本机 Chrome
pnpm build     # 生产构建，输出 dist/
```

真实 Java API / TiDB 人工审核集成测试由仓库根目录的 Maven 测试启动，使用
`playwright.live.config.js`，具体运行条件见根目录 README。

## 代码位置

| 目录或文件 | 用途 |
| --- | --- |
| `src/main.js` | 应用入口 |
| `src/router/index.js` | 页面路由 |
| `src/views/` | 控制台、SKILL、MCP、智能体、任务和客户关系页面 |
| `src/components/` | 通用组件、SKILL 编辑及人工审核组件 |
| `src/api/client.js` | 请求、超时、错误处理和下载 |
| `src/api/modules/` | 按业务划分的 API 调用 |
| `src/stores/` | 会话状态 |
| `src/composables/` | 会话轮询 |
| `src/utils/` | 展示格式及人工审核数据处理 |
| `src/styles/` | 页面样式 |
| `src/test/fixtures/` | 与 Java 后端共享语义的接口样例 |
| `e2e/` | 浏览器测试 |
| `vite.config.js` | 开发代理与构建配置 |
| `vitest.config.js` | 单元测试配置 |

组件参数使用 `defineProps({ ... })`，事件使用 `defineEmits([...])`。
接口对象继续使用后端的 snake_case 字段。人工审核请求和响应包含 `schema_version: 1`；
维护时参考 `src/utils/review.js` 和 `src/test/fixtures/customer-relation-v1.json`，修改后运行测试。

## 内网使用

维护源码时，带上整个 `web/` 工程及 `pnpm-lock.yaml`。内网需要可用的 npm 镜像或事先准备好的
pnpm 离线依赖缓存；已有完整缓存时可执行 `pnpm install --offline --frozen-lockfile`。
第三方依赖可能包含类型声明，但本项目维护的源码和配置均使用 JavaScript。

部署时将 `dist/` 作为静态站点，配置 `/api/` 同源反向代理到 Java 服务。
Vue Router 使用 history 路由，需要将页面路径回退到 `index.html`。构建后的静态文件可直接带入内网部署。
