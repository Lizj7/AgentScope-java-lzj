import { describe, it, expect } from 'vitest'
import { readEventStream } from './client'
function reader(parts) {
  return new ReadableStream({ start(controller) {
    for (const part of parts) controller.enqueue(part)
    controller.close()
  } }).getReader()
}
describe('SSE response decoding', () => {
  it('handles split UTF-8, CRLF boundaries and multiple events in one chunk', async () => {
    const bytes = new TextEncoder().encode(': heartbeat\r\n\r\nevent: delta\r\ndata: {"text":"你好吗"}\r\n\r\nevent: complete\ndata: {"id":"c1"}\n\n')
    const events = []
    await readEventStream(reader([...bytes].map(byte => Uint8Array.of(byte))), event => events.push(event))
    expect(events).toEqual([{ type: 'delta', data: { text: '你好吗' } }, { type: 'complete', data: { id: 'c1' } }])
  })
  it('reports malformed payloads instead of silently accepting a truncated response', async () => {
    await expect(readEventStream(reader([new TextEncoder().encode('event: delta\ndata: invalid\n\n')]), () => {})).rejects.toThrow()
  })
})
