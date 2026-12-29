import { expect, test } from '@playwright/test'

import { mockLoggedInApi } from './mockApi'

// 모바일에서 사이드 메뉴가 본문 폭을 줄이지 않는지 확인한다(UX-01, #124).
test.use({ viewport: { width: 390, height: 844 } })

const wanted = {
  id: 1,
  requesterId: 1,
  title: '선형대수학 교재 구해요',
  author: '김교수',
  condition: '상',
  price: 12000,
  category: '전공',
  department: '컴퓨터공학과',
  content: '이번 학기에 필요합니다.',
  createdAt: '2026-12-29T10:00:00'
}

const screens = [
  { name: '거래 게시판', path: '/marketplace' },
  { name: '구해요 목록', path: '/wanted' },
  { name: '구해요 상세', path: '/wanted/1' },
  { name: '나의 책방', path: '/mybookstore' },
  { name: '채팅 목록', path: '/chat' }
]

for (const { name, path } of screens) {
  test(`${name} 본문이 화면 폭을 쓴다`, async ({ page }) => {
    await mockLoggedInApi(page, {
      '/api/wanted': { content: [wanted], totalPages: 1 },
      '/api/wanted/1': wanted
    })
    await page.goto(path)

    const heading = page.getByRole('heading').first()
    await expect(heading).toBeVisible()

    // 입력칸의 기본 폭은 OS와 글꼴마다 다르다. 넓은 환경에서도 넘치지 않는지 본다
    await page.evaluate(`
      document.querySelectorAll('input').forEach(el => (el.size = 40))
      document.querySelectorAll('textarea').forEach(el => (el.cols = 40))
    `)

    // 메뉴 바로 다음 요소가 본문이다
    const menu = page.getByRole('button', { name: '책 판매 글쓰기' })
    const content = menu.locator('xpath=../../following-sibling::*[1]')
    await expect
      .poll(async () => (await content.boundingBox())?.width)
      .toBe(390)
    expect(await page.evaluate('document.documentElement.scrollWidth')).toBe(
      390
    )
  })
}

test('모바일에서 사이드 메뉴의 네 화면으로 이동한다', async ({ page }) => {
  await mockLoggedInApi(page)
  const menus = [
    { label: '책 판매 글쓰기', url: '/bookstore/add' },
    { label: '구하기 게시판', url: '/wanted' },
    { label: '나의 책방', url: '/mybookstore' },
    { label: '거래 채팅', url: '/chat' }
  ]

  for (const { label, url } of menus) {
    await page.goto('/marketplace')
    await page.getByRole('button', { name: label }).click()
    await expect(page).toHaveURL(url)
  }
})
