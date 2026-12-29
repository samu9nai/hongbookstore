import React, {
  createContext,
  useState,
  useEffect,
  useCallback,
  type ReactNode
} from 'react'
import { getMyInfo, logout as apiLogout, type MyInfo } from '../api/auth'
import { USER_STORAGE_KEY } from '../api/client'

/** 로그인한 사용자. 서버는 profileImageUrl만 보내고, 나머지 두 이름은 예전 코드가 대비하던 별칭이다 */
export interface AuthUser extends MyInfo {
  /** 헤더 등이 읽는 프로필 이미지 주소 */
  profileImage?: string | null
  profileImagePath?: string | null
}

export interface AuthContextValue {
  user: AuthUser | null
  isLoggedIn: boolean
  /** 사용자 정보를 불러오는 중인지 나타낸다 */
  isLoading: boolean
  /** 서버가 로그인 쿠키를 심은 뒤 회원 정보를 불러온다. 불러오지 못하면 오류를 던진다 */
  login: () => Promise<void>
  logout: () => Promise<void>
  refreshUser: () => Promise<void>
  updateUser: (partial: Partial<AuthUser>) => void
}

// Context의 기본 모양을 정의
// oxlint-disable-next-line react/only-export-components -- 컨텍스트를 Provider와 같은 파일에 둔다
export const AuthCtx = createContext<AuthContextValue>({
  user: null,
  isLoggedIn: false,
  isLoading: true,
  login: async () => {},
  logout: async () => {},
  refreshUser: async () => {},
  updateUser: () => {}
})

export function AuthProvider({ children }: { children?: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null)
  // 저장된 회원 정보가 있을 때만 서버에 묻는다. 비로그인 방문자는 바로 화면을 본다
  const [isLoading, setIsLoading] = useState(
    () => localStorage.getItem(USER_STORAGE_KEY) !== null
  )

  const loadUser = useCallback(async () => {
    const raw: AuthUser | undefined = await getMyInfo()
    const normalized = {
      ...raw,
      // 호환성: 헤더 등에서 `profileImage`를 참조하므로 alias 제공
      profileImage:
        raw?.profileImage ??
        raw?.profileImageUrl ??
        raw?.profileImagePath ??
        null
    }
    setUser(normalized)
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(normalized))
  }, [])

  // 앱을 열 때 저장된 회원 정보가 있으면 서버에서 다시 불러온다
  useEffect(() => {
    const restore = async () => {
      if (localStorage.getItem(USER_STORAGE_KEY) !== null) {
        try {
          await loadUser()
        } catch {
          // 401이면 공통 클라이언트가 로그인 화면으로 보낸다
        }
      }
      setIsLoading(false)
    }

    void restore()
  }, [loadUser])

  const isLoggedIn = !!user

  const logout = async () => {
    await apiLogout()
    try {
      const uid = user && user.id ? String(user.id) : null
      if (uid) {
        localStorage.removeItem(`userLocations:${uid}`)
        localStorage.removeItem(`userLocation:${uid}`)
      }
      // 과거 공용 키가 남아있을 수 있으므로 함께 정리
      localStorage.removeItem('userLocations')
      localStorage.removeItem('userLocation')
    } catch {}
    setUser(null)
  }

  // 수동 새로고침
  const refreshUser = async () => {
    if (!user) return
    try {
      await loadUser()
    } catch {}
  }

  // 부분 업데이트(닉네임/이미지 등 클라이언트 선반영)
  const updateUser = (partial: Partial<AuthUser>) => {
    setUser(prev => {
      const next: AuthUser = { ...prev, ...partial }
      // alias 동기화
      if (partial?.profileImageUrl && !partial?.profileImage) {
        next.profileImage = partial.profileImageUrl
      }
      if (partial?.profileImage && !partial?.profileImageUrl) {
        next.profileImageUrl = partial.profileImage
      }
      try {
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(next))
      } catch {}
      return next
    })
  }

  const contextValue: AuthContextValue = {
    user,
    isLoggedIn,
    isLoading,
    login: loadUser,
    logout,
    refreshUser,
    updateUser
  }

  return (
    <AuthCtx.Provider value={contextValue}>
      {/* 로딩 중일 때는 아무것도 안 보여주거나 로딩 스피너 */}
      {!isLoading && children}
    </AuthCtx.Provider>
  )
}
