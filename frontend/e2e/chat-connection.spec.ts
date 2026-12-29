import { expect, test, type Page, type WebSocketRoute } from '@playwright/test'

import { mockLoggedInApi } from './mockApi'

// 채팅 서버(STOMP) 대신 답한다. 거절할 때는 실제 서버처럼 ERROR 프레임을 보내고 연결을 닫는다.
const NUL = String.fromCharCode(0)
const frame = (command: string, headers: Record<string, string>, body = '') =>
  [command, ...Object.entries(headers).map(([k, v]) => `${k}:${v}`)].join(
    '\n'
  ) + `\n\n${body}${NUL}`

const chatMessage = (messageId: number, message: string) => ({
  messageId,
  senderId: 2,
  receiverId: 1,
  message,
  sentAt: '2026-12-29T12:00:00'
})

const mockChat = async (page: Page, rejectFirst = false) => {
  const history = [chatMessage(1, '책 아직 있나요?')]
  const sockets: WebSocketRoute[] = []
  const sent: string[] = []
  const subscriptions: string[] = []
  // 연결이 열릴 때마다 그때까지 온 회원 정보 요청 수를 적는다
  let profileRequests = 0
  const profileRequestsAtConnect: number[] = []
  page.on('request', request => {
    if (request.url().endsWith('/api/my/profile')) profileRequests++
  })
  await mockLoggedInApi(page, {
    '/api/chat/rooms/7': { id: 7, buyerId: 1, sellerId: 2, salePostId: null },
    '/api/chat/room/7/messages': history
  })
  await page.routeWebSocket(/\/ws-stomp\/websocket$/, ws => {
    sockets.push(ws)
    profileRequestsAtConnect.push(profileRequests)
    const attempt = sockets.length
    ws.onMessage(data => {
      const text = String(data)
      if (text.startsWith('CONNECT')) {
        if (rejectFirst && attempt === 1) {
          ws.send(frame('ERROR', { message: 'rejected' }))
          void ws.close()
        } else {
          ws.send(frame('CONNECTED', { version: '1.2', 'heart-beat': '0,0' }))
        }
      }
      if (text.startsWith('SEND')) sent.push(text)
      if (text.includes('destination:/sub/chat/room/7'))
        subscriptions.push(/^id:(.*)$/m.exec(text)?.[1] ?? '')
    })
  })
  return { history, sockets, sent, subscriptions, profileRequestsAtConnect }
}

const sendButton = (page: Page) =>
  page.getByPlaceholder('메시지').locator('xpath=following-sibling::button')

test('연결이 끊기면 알리고, 다시 연결하면 놓친 메시지를 보여 준다', async ({
  page
}) => {
  const { history, sockets, sent } = await mockChat(page)
  await page.goto('/chat/7')
  // 메시지마다 시각이 하나씩 붙는다. 머리말도 메시지 내용을 보여 줘서 시각으로 센다
  const messageTimes = page.getByText('오후 12:00')
  await expect(messageTimes).toHaveCount(1)

  const input = page.getByPlaceholder('메시지')
  await input.fill('지금 볼까요?')
  await expect(sendButton(page)).toBeEnabled()

  history.push(chatMessage(2, '끊긴 동안 온 메시지'))
  await sockets[0].close()
  await expect(page.getByRole('status')).toContainText('다시 연결하고 있어요')
  await expect(sendButton(page)).toBeDisabled()
  await input.press('Enter')
  await expect(input).toHaveValue('지금 볼까요?')

  await expect(page.getByText('끊긴 동안 온 메시지').last()).toBeVisible()
  await expect(messageTimes).toHaveCount(2)
  await expect(page.getByRole('status')).toHaveCount(0)
  await sendButton(page).click()
  await expect.poll(() => sent.length).toBe(1)
  expect(sent[0]).toContain('지금 볼까요?')
  await expect(input).toHaveValue('')
})

test('연결할 때마다 먼저 로그인을 확인하고, 거절당하면 다시 연결한다', async ({
  page
}) => {
  const { sockets, profileRequestsAtConnect } = await mockChat(page, true)
  await page.goto('/chat/7')

  await page.getByPlaceholder('메시지').fill('안녕')
  await expect(sendButton(page)).toBeEnabled()
  expect(sockets).toHaveLength(2)
  const [first, second] = profileRequestsAtConnect
  expect(first).toBeGreaterThan(0)
  expect(second).toBeGreaterThan(first)
})

test('놓친 메시지를 불러오는 동안 새 메시지가 와도 순서를 지킨다', async ({
  page
}) => {
  const { history, sockets, subscriptions } = await mockChat(page)
  await page.goto('/chat/7')
  const messages = page.getByText(/^메시지 \d$/)
  await expect.poll(() => subscriptions.length).toBe(1)

  history.push(chatMessage(2, '메시지 2'), chatMessage(3, '메시지 3'))
  // 새 메시지가 화면에 나온 뒤에 놓친 메시지 목록을 돌려준다
  await page.route('**/api/chat/room/7/messages', async route => {
    await expect(messages.last()).toBeVisible()
    await route.fallback()
  })
  await sockets[0].close()
  await expect.poll(() => subscriptions.length).toBe(2)
  sockets[1].send(
    frame(
      'MESSAGE',
      { subscription: subscriptions[1], 'message-id': '1' },
      JSON.stringify(chatMessage(3, '메시지 3'))
    )
  )

  // 머리말은 메시지 하나를 제목으로 보여 준다. 목록은 그 뒤에 나온다
  await expect
    .poll(async () => (await messages.allTextContents()).slice(-2))
    .toEqual(['메시지 2', '메시지 3'])
})

test('구독을 거절당하면 다시 연결하지 않고 알린다', async ({ page }) => {
  const { sockets } = await mockChat(page)
  await page.goto('/chat/7')
  await page.getByPlaceholder('메시지').fill('안녕')
  await expect(sendButton(page)).toBeEnabled()

  sockets[0].send(frame('ERROR', { message: 'rejected' }))
  await sockets[0].close()

  await expect(page.getByRole('status')).toContainText('연결할 수 없어요')
  await page.waitForTimeout(4000)
  expect(sockets).toHaveLength(1)
  await expect(sendButton(page)).toBeDisabled()
})
