import api, { type ApiResponse } from '@/shared/api/client'

/**
 * 계정 탈퇴(소프트 삭제). 성공하면 서버가 로그인 쿠키를 지우고 남은 토큰을 거절한다.
 */
export const deactivateAccount = async (reason?: string): Promise<unknown> => {
  const payload = reason ? { reason } : {}
  const res = await api.post<Partial<ApiResponse> | undefined>(
    '/my/deactivate',
    payload
  )
  return res?.data
}
