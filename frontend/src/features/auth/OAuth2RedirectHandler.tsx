import React, { useEffect, useContext } from 'react'
import { useNavigate } from 'react-router-dom'
import { AuthCtx } from '@/shared/contexts/AuthContext' // 전역 상태 관리를 위한 Context
import styled, { keyframes } from 'styled-components'

// 스타일 정의
const FullPageContainer = styled.div`
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100vh;
  background-color: #f8f9fa;
`

const spin = keyframes`
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
`

const Loader = styled.div`
  border: 5px solid #e9ecef;
  border-top: 5px solid #7c3aed;
  border-radius: 50%;
  width: 50px;
  height: 50px;
  animation: ${spin} 1s linear infinite;
`

const LoadingText = styled.p`
  margin-top: 1.5rem;
  font-size: 1.1rem;
  font-weight: 500;
  color: #495057;
`

/**
 * OAuth2 소셜 로그인 성공 시, 백엔드로부터 리다이렉트되는 컴포넌트
 * 서버가 심은 쿠키로 회원 정보를 불러와 최종 로그인 절차를 완료
 */
function OAuth2RedirectHandler() {
  const navigate = useNavigate()
  const { login } = useContext(AuthCtx)

  useEffect(() => {
    // 토큰은 서버가 쿠키에 담았다. 회원 정보를 불러와 로그인을 확인한다
    login()
      // history에 현재 페이지를 남기지 않기 위해 replace: true 옵션을 사용.
      .then(() => navigate('/', { replace: true }))
      .catch(() => navigate('/login?error=profile_failed', { replace: true }))
  }, [navigate, login])

  // 이 컴포넌트는 로직만 처리하고 바로 다른 곳으로 이동하므로, 사용자에게는 이 로딩 화면만 잠깐 보이거나 아예 보이지 않을 수 있다.
  return (
    <FullPageContainer>
      <Loader />
      <LoadingText>로그인 정보를 처리 중입니다...</LoadingText>
    </FullPageContainer>
  )
}

export default OAuth2RedirectHandler
