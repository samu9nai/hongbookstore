import axios, {
  type AxiosError,
  type AxiosInstance,
  type AxiosRequestConfig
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

const instance = axios.create({
  baseURL: apiBase
})

// 2. 요청(Request) 인터셉터
instance.interceptors.request.use(
  config => {
    // 요청을 보내기 전에 로컬 스토리지에서 토큰을 가져옵니다.
    const token = localStorage.getItem('accessToken')
    if (token) {
      // 토큰이 있으면 Authorization 헤더에 추가합니다.
      config.headers['Authorization'] = `Bearer ${token}`
    }
    return config
  },
  error => {
    // 요청 에러가 발생했을 때의 처리
    return Promise.reject(error)
  }
)

// 3. 응답(Response) 인터셉터
instance.interceptors.response.use(
  response => {
    // 정상 응답이 왔을 때, response.data만 반환하여 사용하기 편하게 합니다.
    return response.data
  },
  async (error: ModerationError) => {
    // 에러 응답이 왔을 때의 처리
    const { response } = error

    // 401 Unauthorized 에러 처리: 토큰을 보낸 요청만 자동 로그아웃한다.
    // 비로그인 방문자는 보던 화면에 남긴다.
    if (response?.status === 401 && error.config?.headers.Authorization) {
      console.error('인증되지 않은 요청입니다. 자동 로그아웃됩니다.')
      localStorage.removeItem('accessToken')
      localStorage.removeItem('refreshToken')
      localStorage.removeItem('user')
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
