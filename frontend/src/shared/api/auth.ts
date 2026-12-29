import api, { USER_STORAGE_KEY, type ApiResponse } from './client'

/**
 * /my/profile 응답. 서버 DTO의 모든 필드를 확인하지 않았으므로 앱이 읽는 필드만 적고
 * 나머지는 열어 둔다
 */
export interface MyInfo {
  id?: number
  username?: string
  email?: string
  univEmail?: string
  profileImageUrl?: string | null
  [key: string]: unknown
}

/** 예전 코드가 대비하던 axios 원본 응답 모양({ data: { data } })까지 받는다 */
type MyInfoResponse = Partial<ApiResponse<MyInfo>> & {
  data?: MyInfo & { data?: MyInfo }
}

/**
 * 현재 로그인한 사용자의 정보를 서버에서 가져옵니다.
 * 페이지 새로고침이나 마이페이지 접근 시 사용됩니다.
 */
export const getMyInfo = async (): Promise<MyInfo | undefined> => {
  const response = await api.get<MyInfoResponse>('/my/profile')

  if (response && response.success) {
    return response.data // 이게 이미 UserResponseDTO면 OK!
  } else if (response && response.data && response.data.data) {
    // 혹시 axios 기본구조면 이렇게:
    return response.data.data
  } else {
    throw new Error(response?.message || '내 정보 조회에 실패했습니다.')
  }
}

/**
 * 현재 로그인된 계정을 탈퇴
 * 소셜 로그인 환경이므로 비밀번호 확인 절차는 제거
 * (실제 서비스라면 '탈퇴' 버튼을 누르면 경고 모달을 한 번 더 띄워주는 것이 좋습니다.)
 */
export const deleteAccount = async (): Promise<unknown> => {
  // 비밀번호 없이, 현재 로그인한 유저의 토큰을 기반으로 탈퇴를 요청
  const response = await api.delete<Partial<ApiResponse>>('/my/profile')

  if (response && response.success) {
    return response.data
  } else {
    throw new Error(response?.message || '계정 탈퇴에 실패했습니다.')
  }
}

/**
 * 서버가 토큰을 폐기하고 쿠키를 지운다. 쿠키는 스크립트로 지울 수 없으므로
 * 요청이 실패하면 로그인한 상태로 두고 오류를 던진다.
 */
export const logout = async (): Promise<void> => {
  await api.post('/auth/logout')
  localStorage.removeItem(USER_STORAGE_KEY)

  // 로그아웃 후 로그인 페이지로 이동시키는 것이 일반적
  window.location.href = '/login'
}
