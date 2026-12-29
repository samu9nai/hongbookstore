// @vitest-environment jsdom
import { act } from 'react'
import { createRoot, type Root } from 'react-dom/client'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import type { InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import api from '@/shared/api/client'
import { WritingProvider } from '@/shared/contexts/WritingContext'
import WantedDetail from './WantedDetail'

// 작성자 본인으로 보이도록 id가 1인 JWT 모양의 토큰을 둔다(서명은 검사하지 않는다)
const payload = btoa(JSON.stringify({ id: 1, nickname: 'writer' }))
const token = `e30.${payload}.sig`

describe('WantedDetail 삭제', () => {
  let container: HTMLDivElement
  let root: Root
  const originalAdapter = api.defaults.adapter
  const adapter = vi.fn((config: InternalAxiosRequestConfig) => {
    const reply = (data: unknown, status = 200) =>
      Promise.resolve({ data, status, statusText: '', headers: {}, config })
    if (config.method === 'delete') return reply('', 204)
    if (config.url?.endsWith('/comments')) return reply([])
    return reply({
      data: { id: 7, requesterId: 1, title: '자료구조 책 구해요' }
    })
  })

  beforeEach(() => {
    ;(
      globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }
    ).IS_REACT_ACT_ENVIRONMENT = true
    localStorage.setItem('accessToken', token)
    adapter.mockClear()
    api.defaults.adapter = adapter
    container = document.createElement('div')
    document.body.appendChild(container)
    root = createRoot(container)
  })

  afterEach(() => {
    act(() => root.unmount())
    container.remove()
    localStorage.clear()
    api.defaults.adapter = originalAdapter
  })

  const deleteCalls = () =>
    adapter.mock.calls.filter(([config]) => config.method === 'delete')

  const clickButton = (text: string) => {
    const button = [...container.querySelectorAll('button')].find(
      b => b.textContent?.trim() === text
    )
    expect(button, `${text} 버튼`).toBeTruthy()
    act(() => button!.click())
  }

  it('삭제 버튼은 확인 모달을 열고, 확인을 눌러야 삭제 요청을 보낸다', async () => {
    await act(async () => {
      root.render(
        <WritingProvider>
          <MemoryRouter initialEntries={['/wanted/7']}>
            <Routes>
              <Route
                path="/wanted/:id"
                element={<WantedDetail />}
              />
              <Route
                path="/wanted"
                element={<div>목록</div>}
              />
            </Routes>
          </MemoryRouter>
        </WritingProvider>
      )
    })

    clickButton('wantedDetail.delete')
    expect(deleteCalls()).toHaveLength(0)
    expect(container.textContent).toContain('wantedDetail.deleteModal.title')

    await act(async () => clickButton('wantedDetail.deleteModal.confirm'))
    expect(deleteCalls()).toHaveLength(1)
  })
})
