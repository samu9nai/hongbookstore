import api from './client'

/** 서버가 보낸 알림. JSON이면 파싱한 값, 아니면 원문 문자열이다 */
export type NotificationHandler = (event: unknown) => void

const RETRY_DELAY_MS = 3000

// 헤더와 채팅방이 연결 하나를 함께 쓴다
const handlers = new Set<NotificationHandler>()
let source: EventSource | null = null
let retryTimer: ReturnType<typeof setTimeout> | null = null
let rejected = false // 직전 연결을 서버가 거절했는지

function safeEnv(): Partial<ImportMetaEnv> {
  try {
    return import.meta?.env ?? {}
  } catch {
    return {}
  }
}

function resolveBackendOrigin(): string | null {
  const env = safeEnv()
  const pageHttps =
    typeof window !== 'undefined' && window.location.protocol === 'https:'

  // ChatRoom 등에서 WS_ENDPOINT로부터 심어둔 백엔드 host 재사용
  const fromWsGlobal =
    typeof window !== 'undefined' && window.__HBS_BACKEND_HOST__
      ? (pageHttps ? 'https:' : 'http:') + '//' + window.__HBS_BACKEND_HOST__
      : null

  // 우선순위: VITE_BACKEND_ORIGIN > VITE_API_BASE > VITE_WS_BASE(스킴 전환) > 전역 WS 호스트 > (로컬) localhost
  const candidates = [
    env.VITE_BACKEND_ORIGIN,
    env.VITE_API_BASE,
    env.VITE_WS_BASE,
    fromWsGlobal,
    typeof window !== 'undefined' && window.location.port === '5173'
      ? 'http://localhost:8080'
      : null
  ].filter((v): v is string => Boolean(v))

  for (const raw of candidates) {
    try {
      const base =
        typeof window !== 'undefined'
          ? window.location.origin
          : 'https://example.com'
      const u = new URL(raw, base)

      // ws/wss로 들어오면 http/https로 전환(페이지 스킴 기준)
      if (u.protocol === 'ws:' || u.protocol === 'wss:') {
        u.protocol = pageHttps ? 'https:' : 'http:'
      }
      return `${u.protocol}//${u.host}` // 경로/쿼리 제거, host만 사용
    } catch {
      // 다음 후보 시도
    }
  }

  // 백엔드 후보를 못 찾은 경우(배포 오리진으로 붙지 않도록 null)
  if (
    typeof window !== 'undefined' &&
    /\.vercel\.app$/i.test(window.location.hostname)
  ) {
    return null
  }

  // 마지막 폴백: 현재 오리진
  return typeof window !== 'undefined' ? window.location.origin : null
}

const parse = (data: string): unknown => {
  try {
    return JSON.parse(data)
  } catch {
    return data
  }
}

function open(): void {
  const origin = resolveBackendOrigin()
  if (!origin) return

  // 백엔드 주소로 바로 연결하므로 쿠키를 보내려면 withCredentials가 필요하다
  const stream = new EventSource(`${origin}/api/notifications/stream`, {
    withCredentials: true
  })
  source = stream
  stream.addEventListener('notification', (e: MessageEvent<string>) => {
    const event = parse(e.data)
    handlers.forEach(handler => handler(event))
  })
  stream.onopen = () => {
    rejected = false
  }
  stream.onerror = () => {
    // 연결이 끊긴 것이면 브라우저가 스스로 다시 연결한다. 서버가 거절하면(401 등) CLOSED가 된다
    if (stream.readyState !== EventSource.CLOSED || source !== stream) return
    source = null
    // 처음 거절당하면 대개 access 토큰이 만료된 것이다. 그동안 온 알림을 놓치므로 바로 다시 연결한다
    retryTimer = setTimeout(() => void reopen(), rejected ? RETRY_DELAY_MS : 0)
    rejected = true
  }
}

// EventSource는 상태 코드를 알려 주지 않는다. 회원 정보를 먼저 불러와, 401이면 공통 클라이언트가
// 토큰을 재발급하거나 로그인 화면으로 보내게 한다
async function reopen(): Promise<void> {
  try {
    await api.get('/my/profile')
  } catch {
    // 서버가 잠시 멈춘 경우다. 아래에서 다시 연결해 본다
  }
  retryTimer = null
  if (handlers.size > 0 && !source) open()
}

/** 알림을 구독한다. 돌려준 함수를 부르면 구독을 끝내고, 마지막 구독이면 연결도 닫는다 */
export function subscribeNotifications(
  handler: NotificationHandler
): () => void {
  handlers.add(handler)
  if (!source && !retryTimer) open()

  return () => {
    handlers.delete(handler)
    if (handlers.size > 0) return
    if (retryTimer) clearTimeout(retryTimer)
    retryTimer = null
    rejected = false
    source?.close()
    source = null
  }
}
