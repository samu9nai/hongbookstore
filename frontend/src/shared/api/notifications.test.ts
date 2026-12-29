// @vitest-environment jsdom
import type { InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import api from './client'
import { subscribeNotifications } from './notifications'

/** jsdom에는 EventSource가 없다. 서버가 보낸 이벤트와 연결 상태를 테스트가 직접 정한다 */
class FakeEventSource extends EventTarget {
  static readonly CLOSED = 2
  static instances: FakeEventSource[] = []
  readyState = 1
  onopen: (() => void) | null = null
  onerror: (() => void) | null = null

  constructor(
    readonly url: string,
    readonly init: EventSourceInit
  ) {
    super()
    FakeEventSource.instances.push(this)
  }

  close() {
    this.readyState = 2
  }

  receive(data: unknown) {
    this.dispatchEvent(
      new MessageEvent('notification', { data: JSON.stringify(data) })
    )
  }

  accept() {
    this.onopen?.()
  }

  fail(readyState: number) {
    this.readyState = readyState
    this.onerror?.()
  }
}

describe('subscribeNotifications', () => {
  const originalAdapter = api.defaults.adapter
  const adapter = vi.fn((config: InternalAxiosRequestConfig) =>
    Promise.resolve({
      data: {},
      status: 200,
      statusText: '',
      headers: {},
      config
    })
  )
  const streams = FakeEventSource.instances
  let unsubscribes: (() => void)[] = []
  const subscribe = (handler = vi.fn()) => {
    const unsubscribe = subscribeNotifications(handler)
    unsubscribes.push(unsubscribe)
    return { handler, unsubscribe }
  }

  beforeEach(() => {
    vi.useFakeTimers()
    vi.stubGlobal('EventSource', FakeEventSource)
    api.defaults.adapter = adapter
  })

  afterEach(() => {
    unsubscribes.forEach(unsubscribe => unsubscribe())
    unsubscribes = []
    streams.length = 0
    adapter.mockClear()
    api.defaults.adapter = originalAdapter
    vi.unstubAllGlobals()
    vi.useRealTimers()
  })

  it('연결 하나를 함께 쓰고, 하나가 나가도 나머지는 알림을 받는다', () => {
    const header = subscribe()
    const chatRoom = subscribe()
    expect(streams).toHaveLength(1)
    expect(streams[0].init.withCredentials).toBe(true)
    expect(streams[0].url).not.toContain('token')

    streams[0].receive({ id: 1 })
    chatRoom.unsubscribe()
    streams[0].receive({ id: 2 })

    expect(chatRoom.handler.mock.calls).toEqual([[{ id: 1 }]])
    expect(header.handler.mock.calls).toEqual([[{ id: 1 }], [{ id: 2 }]])
  })

  it('마지막 구독이 나가면 연결을 닫고, 다시 구독하면 새로 연결한다', () => {
    subscribe().unsubscribe()
    expect(streams[0].readyState).toBe(2)

    const { handler } = subscribe()
    expect(streams).toHaveLength(2)
    streams[1].receive({ id: 3 })
    expect(handler).toHaveBeenCalledWith({ id: 3 })
  })

  it('서버가 거절하면 회원 정보를 확인한 뒤 바로 다시 연결한다', async () => {
    const { handler } = subscribe()
    streams[0].fail(2)
    await vi.advanceTimersByTimeAsync(0)

    expect(adapter.mock.calls.map(([config]) => config.url)).toEqual([
      '/my/profile'
    ])
    expect(streams).toHaveLength(2)
    streams[1].receive({ id: 4 })
    expect(handler).toHaveBeenCalledWith({ id: 4 })
  })

  it('거듭 거절당하면 3초 간격으로 다시 연결하고, 연결되면 간격을 되돌린다', async () => {
    subscribe()
    streams[0].fail(2)
    await vi.advanceTimersByTimeAsync(0)
    streams[1].fail(2)
    await vi.advanceTimersByTimeAsync(2999)
    expect(streams).toHaveLength(2)
    await vi.advanceTimersByTimeAsync(1)
    expect(streams).toHaveLength(3)

    streams[2].accept()
    streams[2].fail(2)
    await vi.advanceTimersByTimeAsync(0)
    expect(streams).toHaveLength(4)
  })

  it('끊긴 연결을 브라우저가 다시 잇는 동안에는 새로 연결하지 않는다', async () => {
    subscribe()
    streams[0].fail(0)
    await vi.advanceTimersByTimeAsync(10_000)
    expect(streams).toHaveLength(1)
  })

  it('다시 연결하기 전에 모두 나가면 연결하지 않는다', async () => {
    const { unsubscribe } = subscribe()
    streams[0].fail(2)
    unsubscribe()
    await vi.advanceTimersByTimeAsync(10_000)
    expect(streams).toHaveLength(1)
    expect(adapter).not.toHaveBeenCalled()
  })
})
