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

## 聊天入口

`/runs` 为默认聊天入口。未选择智能体时直接进行多轮 LLM 对话；输入 `@` 并从候选列表选择
智能体，或点击 `@ 智能体`，仅当前消息发送 `agent_id`。发送完成后清除本轮选择。
聊天 ID 保存在 `?conversation=...`，刷新会恢复历史；左侧可以选择历史或新建对话。
分析任务卡片复用阶段进度和人工审核组件，后台轮询完成后将最终报告显示在聊天中。
`/tasks` 默认打开历史记录，选中任务后进入“任务详情”，API `/sessions` 保持兼容。

普通聊天只依赖模型目录，不依赖存在智能体。模型失败保留失败消息并提供重试；
网络异常保留输入及幂等请求 ID。普通聊天使用 POST SSE 逐段显示，首段到达前显示等待状态；收到 `accepted` 后清空输入框。
流式消息接口总超时 210 秒，其他接口保留原超时。任务页顶部“返回对话”通过 query 和
sessionStorage 保存的聊天 ID 恢复原对话。
后端依赖当前 DDL 中的 `jng_chat_conversation`、`jng_chat_message`，数据库准备见 [交付手册](../docs/PROJECT_HANDOVER.md#deployment)。消息 API 与聊天表独立于工作流表。

主要文件：`src/views/ChatView.vue`、`src/api/modules/conversations.js`、
`src/components/sessions/AgentTaskCard.vue` 和 `src/styles/chat.css`。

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
