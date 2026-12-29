import type { Page } from '@playwright/test'

// 앱이 토큰의 만료 시각을 읽으므로 JWT 모양으로 만든다. 서명은 확인하지 않는다.
const payload = Buffer.from(JSON.stringify({ exp: 4102444800 }))
const TOKEN = `e2e.${payload.toString('base64')}.e2e`

/** 로그인한 재학생으로 화면을 열고, 적지 않은 API에는 빈 목록을 돌려준다. */
export const mockLoggedInApi = async (
  page: Page,
  responses: Record<string, unknown> = {}
) => {
  await page.addInitScript(
    token => localStorage.setItem('accessToken', token),
    TOKEN
  )
  const bodies: Record<string, unknown> = {
    '/api/my/profile': {
      success: true,
      message: '',
      data: { id: 1, username: '테스터', studentVerified: true }
    },
    ...responses
  }
  await page.route(
    url => url.pathname.startsWith('/api/'),
    route => {
      const { pathname } = new URL(route.request().url())
      return route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(bodies[pathname] ?? [])
      })
    }
  )
}
