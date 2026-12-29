import type { Page } from '@playwright/test'

/** 로그인한 재학생으로 화면을 열고, 적지 않은 API에는 빈 목록을 돌려준다. */
export const mockLoggedInApi = async (
  page: Page,
  responses: Record<string, unknown> = {}
) => {
  // 토큰은 HttpOnly 쿠키에 있어 앱이 읽지 않는다. 저장된 회원 정보가 로그인했다는 표시다
  await page.addInitScript(`localStorage.setItem('user', '{"id":1}')`)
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
