// @vitest-environment jsdom
import { act } from 'react'
import { createRoot, type Root } from 'react-dom/client'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import type { InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import api from '@/shared/api/client'
import { AuthCtx } from '@/shared/contexts/AuthContext'
import { WritingProvider } from '@/shared/contexts/WritingContext'
import WantedDetail from './WantedDetail'

// 작성자 본인(id 1)으로 로그인한 상태
const auth = {
  user: { id: 1 },
  isLoggedIn: true,
  isLoading: false,
  login: async () => {},
  logout: async () => {},
  refreshUser: async () => {},
  updateUser: () => {}
}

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
    adapter.mockClear()
    api.defaults.adapter = adapter
    container = document.createElement('div')
    document.body.appendChild(container)
    root = createRoot(container)
  })

  afterEach(() => {
    act(() => root.unmount())
    container.remove()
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
        <AuthCtx.Provider value={auth}>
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
        </AuthCtx.Provider>
      )
    })

    clickButton('wantedDetail.delete')
    expect(deleteCalls()).toHaveLength(0)
    expect(container.textContent).toContain('wantedDetail.deleteModal.title')

    await act(async () => clickButton('wantedDetail.deleteModal.confirm'))
    expect(deleteCalls()).toHaveLength(1)
  })
})
