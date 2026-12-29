import { expect, test } from '@playwright/test'

import { mockLoggedInApi } from './mockApi'

// 401 처리는 공통 클라이언트 한 곳에서 한다(FE-03, #127).
const unauthorized = {
  status: 401,
  contentType: 'application/json',
  body: JSON.stringify({ status: 401, error: 'Unauthorized' })
}

test('로그인한 회원의 요청이 401을 받으면 로그인 화면으로 보낸다', async ({
  page
}) => {
  await mockLoggedInApi(page)
  await page.route('**/api/my/likes', route => route.fulfill(unauthorized))

  // 토큰을 다시 넣는 초기화 스크립트가 있어 저장소 대신 이동한 주소로 확인한다
  await page.goto('/marketplace')
  await expect(page).toHaveURL('/login')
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
  await page.evaluate(`
    localStorage.setItem('accessToken', 'e30.' + btoa('{"id":1}') + '.sig')
    localStorage.setItem('user', '{"id":1}')
  `)

  await page.goto('/marketplace')
  await expect(page).toHaveURL('/login')
  expect(await page.evaluate(`localStorage.getItem('accessToken')`)).toBeNull()
  // 남아 있으면 비로그인 화면이 내 글의 수정·삭제 버튼을 보여 준다
  expect(await page.evaluate(`localStorage.getItem('user')`)).toBeNull()
})
