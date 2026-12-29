import axios, {
  type AxiosError,
  type AxiosInstance,
  type AxiosRequestConfig,
  type InternalAxiosRequestConfig
} from 'axios'

/** 백엔드 공통 응답 형식(common/dto/ApiResponse.java) */
export interface ApiResponse<T = unknown> {
  success: boolean
  message: string
  data: T
}

/** 400 응답의 data에 모더레이션 결과가 들어 있을 때 인터셉터가 붙이는 필드 */
export interface ModerationError extends AxiosError {
  isModeration?: boolean
  field?: string
  predictionLevel?: string
  malicious?: unknown
  clean?: unknown
  reason?: string
}

interface ModerationDetail {
  field?: string
  predictionLevel?: string
  malicious?: unknown
  clean?: unknown
  reason?: string
}

type DataRequest = <T = unknown>(
  url: string,
  config?: AxiosRequestConfig
) => Promise<T>
type DataBodyRequest = <T = unknown>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig
) => Promise<T>

/**
 * 응답 인터셉터가 response.data를 돌려주므로 요청 메서드는 AxiosResponse가 아니라
 * 응답 본문을 돌려준다. 실행 코드는 axios 인스턴스 그대로이고 타입만 이를 나타낸다.
 */
export interface ApiClient extends Omit<
  AxiosInstance,
  'get' | 'delete' | 'post' | 'put' | 'patch'
> {
  get: DataRequest
  delete: DataRequest
  post: DataBodyRequest
  put: DataBodyRequest
  patch: DataBodyRequest
}

// 1. axios 인스턴스 생성 및 기본 URL 설정
// - 프로덕션(Vercel): '/api'로 서버리스 프록시를 타게 됩니다.
// - 로컬 개발: 필요시 VITE_API_BASE를 'http://localhost:8080/api'로 지정하세요.
const apiBase = import.meta.env?.VITE_API_BASE ?? '/api'

// 토큰은 HttpOnly 쿠키에 있어 스크립트가 읽을 수 없다. 브라우저가 요청마다 붙인다(D-03).
const instance = axios.create({
  baseURL: apiBase,
  withCredentials: true
})

/**
 * 로그인한 회원 정보를 저장하는 키. 쿠키를 읽을 수 없으므로 이 값이 있으면 로그인한 것으로 보고
 * 서버에 회원 정보를 다시 묻는다.
 */
export const USER_STORAGE_KEY = 'user'

let refreshing: Promise<unknown> | null = null

/** 토큰을 재발급한다. 동시에 401을 받은 요청들은 재발급 한 번을 함께 기다린다 */
const refreshTokens = () => {
  const request = () =>
    axios.post(`${apiBase}/auth/refresh`, null, { withCredentials: true })
  // 서버는 쓴 refresh 토큰을 폐기한다. 여러 탭이 같은 토큰을 함께 쓰지 않게 차례를 지킨다
  refreshing ??= (
    navigator.locks
      ? navigator.locks.request('auth-refresh', request)
      : request()
  ).finally(() => {
    refreshing = null
  })
  return refreshing
}

const isUnauthorized = (error: unknown) =>
  (error as AxiosError).response?.status === 401

// 2. 요청 설정: 재발급한 뒤 다시 보낸 요청인지 표시한다
type RetriableConfig = InternalAxiosRequestConfig & {
  retriedAfterRefresh?: boolean
}

// 3. 응답(Response) 인터셉터
instance.interceptors.response.use(
  response => {
    // 정상 응답이 왔을 때, response.data만 반환하여 사용하기 편하게 합니다.
    return response.data
  },
  async (error: ModerationError) => {
    // 에러 응답이 왔을 때의 처리
    const { response } = error

    // 로그인한 회원의 401: 토큰을 한 번 재발급하고 요청을 다시 보낸다. 재발급할 수 없으면 로그아웃한다.
    // 비로그인 방문자는 보던 화면에 남긴다.
    if (
      response?.status === 401 &&
      error.config &&
      localStorage.getItem(USER_STORAGE_KEY)
    ) {
      const config: RetriableConfig = error.config
      const refreshed =
        !config.retriedAfterRefresh &&
        (await refreshTokens().then(
          () => true,
          (refreshError: unknown) => {
            // 네트워크 오류처럼 로그인과 상관없는 실패로는 로그아웃하지 않는다
            if (!isUnauthorized(refreshError)) throw error
            return false
          }
        ))
      if (refreshed) {
        config.retriedAfterRefresh = true
        return instance(config)
      }
      localStorage.removeItem(USER_STORAGE_KEY)
      // 페이지를 새로고침하며 이동하여 모든 상태를 초기화합니다.
      window.location.href = '/login'
      return Promise.reject(error)
    }

    // 400 + 모더레이션 에러 표준 처리
    try {
      const body = response?.data as
        Partial<ApiResponse<ModerationDetail | null>> | undefined
      if (
        response &&
        response.status === 400 &&
        body &&
        body.success === false
      ) {
        const d = body.data
        if (d && d.field) {
          // 호출부에서 특정 필드 에러로 쉽게 처리할 수 있도록 힌트 제공
          error.isModeration = true
          error.field = d.field // 예: 'title' | 'content'
          error.predictionLevel = d.predictionLevel // '확실한 비속어' | '애매한 비속어' 등
          error.malicious = d.malicious
          error.clean = d.clean
          error.reason = d.reason
          error.message = body.message || '부적절한 표현이 감지되었습니다.'
        }
      }
    } catch {}

    // 그 외 다른 에러들은 그대로 reject하여, 호출한 쪽에서 catch로 처리할 수 있게 합니다.
    return Promise.reject(error)
  }
)

const api = instance as unknown as ApiClient

export default api
