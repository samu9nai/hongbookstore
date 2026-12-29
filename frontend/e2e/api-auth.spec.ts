import { expect, test } from '@playwright/test'

import { mockLoggedInApi } from './mockApi'

// 401 처리는 공통 클라이언트 한 곳에서 한다(FE-03, #127).
const unauthorized = {
  status: 401,
  contentType: 'application/json',
  body: JSON.stringify({ status: 401, error: 'Unauthorized' })
}

test('토큰을 재발급할 수 없으면 로그인 화면으로 보낸다', async ({ page }) => {
  await mockLoggedInApi(page)
  await page.route('**/api/my/likes', route => route.fulfill(unauthorized))
  await page.route('**/api/auth/refresh', route => route.fulfill(unauthorized))

  // 회원 정보를 다시 넣는 초기화 스크립트가 있어 저장소 대신 이동한 주소로 확인한다
  await page.goto('/marketplace')
  await expect(page).toHaveURL('/login')
})

test('access 토큰이 만료되면 한 번만 재발급하고 요청을 다시 보낸다', async ({
  page
}) => {
  await mockLoggedInApi(page, {
    '/api/my/likes': [],
    '/api/posts': { content: [], last: true }
  })
  // 재발급하기 전에는 모든 API가 401을 돌려준다
  let refreshCount = 0
  const statuses: Record<string, number[]> = {}
  await page.route(
    url => url.pathname.startsWith('/api/'),
    async route => {
      const { pathname } = new URL(route.request().url())
      if (pathname === '/api/auth/refresh') {
        refreshCount++
        await new Promise(resolve => setTimeout(resolve, 200))
        return route.fulfill({ status: 204 })
      }
      const expired = refreshCount === 0
      ;(statuses[pathname] ??= []).push(expired ? 401 : 200)
      return expired ? route.fulfill(unauthorized) : route.fallback()
    }
  )

  await page.goto('/marketplace')
  await expect.poll(() => statuses['/api/my/likes']).toContain(200)
  expect(statuses['/api/my/profile'].slice(0, 2)).toEqual([401, 200])
  expect(refreshCount).toBe(1)
  await expect(page).toHaveURL('/marketplace')
})

test('재발급 서버에 연결할 수 없으면 로그아웃하지 않는다', async ({ page }) => {
  await mockLoggedInApi(page)
  await page.route('**/api/my/likes', route => route.fulfill(unauthorized))
  const refresh = page.waitForEvent('requestfailed', request =>
    request.url().endsWith('/api/auth/refresh')
  )
  await page.route('**/api/auth/refresh', route => route.abort())

  await page.goto('/marketplace')
  await refresh
  await expect(page.getByTitle('사용자 메뉴')).toBeVisible()
  await expect(page).toHaveURL('/marketplace')
})

test('비로그인 방문자는 토큰 재발급을 요청하지 않는다', async ({ page }) => {
  const requested: string[] = []
  page.on('request', request => requested.push(new URL(request.url()).pathname))
  await page.route(
    url => url.pathname.startsWith('/api/'),
    route => route.fulfill(unauthorized)
  )

  await page.goto('/marketplace')
  await expect.poll(() => requested).toContain('/api/posts')
  expect(requested).not.toContain('/api/auth/refresh')
  expect(requested).not.toContain('/api/my/profile')
})

test('비로그인 방문자의 요청이 401을 받아도 보던 화면에 남는다', async ({
  page
}) => {
  const statuses: number[] = []
  page.on('response', res => {
    if (new URL(res.url()).pathname === '/api/posts')
      statuses.push(res.status())
  })
  await page.route(
    url => url.pathname.startsWith('/api/'),
    route => route.fulfill(unauthorized)
  )

  await page.goto('/marketplace')
  await expect(
    page.getByText('게시글을 불러오는 중 오류가 발생했어요', { exact: false })
  ).toBeVisible()
  expect(statuses).toContain(401)
  await expect(page).toHaveURL('/marketplace')
})

test('401로 로그아웃하면 저장된 회원 정보도 지운다', async ({ page }) => {
  await page.route(
    url => url.pathname.startsWith('/api/'),
    route => route.fulfill(unauthorized)
  )
  await page.goto('/login')
  await page.evaluate(`localStorage.setItem('user', '{"id":1}')`)

  await page.goto('/marketplace')
  await expect(page).toHaveURL('/login')
  // 남아 있으면 비로그인 화면이 내 글의 수정·삭제 버튼을 보여 준다
  expect(await page.evaluate(`localStorage.getItem('user')`)).toBeNull()
})
