import { register } from 'node:module'

// 轻量 mock window 定时器，便于在 Node 环境运行轮询与防抖逻辑
if (typeof globalThis.window === 'undefined') {
  globalThis.window = {
    setTimeout: globalThis.setTimeout.bind(globalThis),
    clearTimeout: globalThis.clearTimeout.bind(globalThis)
  }
}

register('./mock-loader.mjs', import.meta.url)
