import { expect, test } from '@playwright/test'

import { mockLoggedInApi } from './mockApi'

// 책 상태는 판매자가 고른 값만 보여 준다. 할인율로 등급을 매기지 않는다(D-10, UX-02, #125).
test('60% 할인한 깨끗한 책을 손상된 책으로 보여 주지 않는다', async ({
  page
}) => {
  const post = {
    postId: 1,
    postTitle: '자료구조',
    postContent: '깨끗한 책입니다.',
    price: 4000,
    originalPrice: 10000,
    status: 'FOR_SALE',
    createdAt: '2026-12-29T10:00:00',
    writingCondition: 'HIGH',
    tearCondition: 'HIGH',
    waterCondition: 'HIGH',
    negotiable: true,
    views: 0,
    contentToxic: false,
    categoryPath: '전공',
    bookId: 1,
    bookTitle: '자료구조',
    author: '홍길동',
    publisher: '홍익출판',
    postImageUrls: [],
    sellerId: 2,
    sellerNickname: '판매자'
  }
  await mockLoggedInApi(page, {
    '/api/posts/1': post,
    '/api/posts/seller/2': [
      { ...post, postId: 2, bookTitle: '운영체제', originalPrice: null }
    ]
  })
  await page.goto('/posts/1')

  await expect(page.getByText('필기 상태')).toBeVisible()
  await expect(page.getByText('60% 할인')).toBeVisible()
  await expect(page.getByText('상', { exact: true })).toHaveCount(3)
  await expect(page.getByText('하', { exact: true })).toHaveCount(0)

  // 판매자의 다른 책 목록에도 등급을 붙이지 않는다
  await page.getByRole('button', { name: /다른 책/ }).click()
  await expect(page.getByText('운영체제').first()).toBeVisible()
  await expect(page.getByText('상', { exact: true })).toHaveCount(3)
})
