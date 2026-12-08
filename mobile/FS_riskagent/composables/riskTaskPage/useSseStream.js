import { ref } from 'vue';
import {
  tt_getLoginToken,
  tt_getUserInfo,
} from '@/common/utils/toolJS/JS_SDK_API';
import { alertMessage } from '@/common/utils/toolJS/messageToast';
import { fetchEventSource } from 'fetch-event-source-sse';

const MAX_PARSE_RETRY = 2;
const RECONNECT_ABORT_MSG = '__RECONNECT_ABORT__';

/**
 * 杭易联 SSE 流式传输管理（单一职责）：
 * - 组装流式网关地址并建立 fetchEventSource 连接
 * - 手动按 `\n\n` 拆帧，解析标准 `event:` 与 `data:`
 * - 处理 JSON 断帧解析失败自动重连与 AbortController 中止
 */
export function useSseStream() {
  const streamConnected = ref(false);
  let streamController = null;
  let parseRetryCount = 0;

  function buildStreamUrl(token, operNo) {
    let url = `/FsHarmony/ai/common/aigcQa?downloadtoken=${token}&downloadoperno=${operNo}`;
    const originIp = location.origin;
    if (originIp.indexOf('localhost') > -1) {
      url = 'http://192.68.70.61:7443' + url;
    } else {
      url = originIp + url;
    }
    return url;
  }

  function resetParseRetry() {
    parseRetryCount = 0;
  }

  function abortStream() {
    streamController?.abort();
  }

  function isReconnectAbort(reason) {
    return reason?.message === RECONNECT_ABORT_MSG;
  }

  function parseSingleFrame(msg, { onEvent, onParseRetry, onParseExhausted }) {
    if (!msg.trim()) return;
    const lines = msg.split(/\r?\n/);
    let eventType = '';
    const dataLines = [];
    for (const line of lines) {
      if (line.startsWith('event:')) {
        eventType = line.slice(6).trim();
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trim());
      }
    }
    if (dataLines.length === 0) return;
    const jsonStr = dataLines.join('\n');
    try {
      const data = JSON.parse(jsonStr);
      parseRetryCount = 0;
      onEvent?.(eventType, data);
    } catch (e) {
      console.log('SSE JSON解析失败', jsonStr, e);
      if (parseRetryCount < MAX_PARSE_RETRY) {
        parseRetryCount++;
        streamController?.abort();
        onParseRetry?.();
        return;
      }
      streamController?.abort();
      parseRetryCount = 0;
      onParseExhausted?.();
    }
  }

  async function openStream({
    conversationId,
    body,
    onOpen,
    onEvent,
    onDone,
    onClose,
    onParseRetry,
    onParseExhausted,
  }) {
    streamConnected.value = false;
    streamController = new AbortController();
    const { token } = await tt_getLoginToken();
    const { operNo } = await tt_getUserInfo();
    const url = buildStreamUrl(token, operNo);
    const jumpurl = `/api/v1/conversations/${conversationId}/messages/stream`;

    await fetchEventSource(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        headerData: {
          'Content-Type': 'application/json;charset=UTF-8',
          token,
        },
        requestMethod: 'POST',
        urlKey: 'HYL_URL_RISK_AGENT',
        urlPath: jumpurl,
        bodyData: { id: conversationId, ...body },
      }),
      stream: false,
      signal: streamController.signal,
      openWhenHidden: true,
      onopen: async (event) => {
        streamConnected.value = true;
        onOpen?.();
        if (event.status !== 200) {
          alertMessage('服务异常，稍后再试');
          return;
        }
        const decoder = new TextDecoder();
        const reader = event.body.getReader();
        let prefix = '';
        while (true) {
          const { value, done } = await reader.read();
          if (done) {
            await onDone?.();
            break;
          }
          const chunk = prefix + decoder.decode(value, { stream: true });
          prefix = '';
          const frames = chunk.split(/\r?\n\r?\n/);
          if (!/\r?\n\r?\n$/.test(chunk)) {
            prefix = frames.pop() || '';
          }
          for (const frame of frames) {
            parseSingleFrame(frame, { onEvent, onParseRetry, onParseExhausted });
          }
        }
      },
      onerror: (e) => {
        console.log('fetchEventSource error:', e);
        if (
          e?.name === 'AbortError' &&
          parseRetryCount > 0 &&
          parseRetryCount <= MAX_PARSE_RETRY
        ) {
          throw new Error(RECONNECT_ABORT_MSG);
        }
        throw e;
      },
      onclose: () => {
        onClose?.();
      },
    });
  }

  return {
    streamConnected,
    openStream,
    abortStream,
    resetParseRetry,
    isReconnectAbort,
  };
}
