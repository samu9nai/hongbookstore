import React, { useContext } from 'react'
import styled, { keyframes } from 'styled-components'
import { useTranslation } from 'react-i18next'
import { AuthCtx } from '../contexts/AuthContext'

const fadeIn = keyframes`
  from { opacity: 0; transform: translateY(20px); }
  to { opacity: 1; transform: translateY(0); }
`

const Sidebar = styled.div`
  min-width: 200px;
  max-width: 220px;
  margin-right: 2rem;
  position: sticky;
  top: 120px;
  height: fit-content;
  z-index: 2;

  @media (max-width: 768px) {
    position: static;
    width: 100%;
    max-width: none;
    margin: 72px 0 0; // 고정된 헤더 아래에 둔다
  }
`

const SubMenuContainer = styled.div`
  display: flex;
  flex-direction: column;
  gap: 1rem;
  background: var(--surface);
  border-radius: var(--radius-xl);
  padding: 1.5rem 1rem;
  box-shadow: var(--shadow);
  border: 1px solid var(--border);
  animation: ${fadeIn} 0.6s ease-out 0.3s backwards;

  @media (max-width: 768px) {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0.5rem;
    padding: 0.75rem;
  }
`

// active는 SidebarMenu가 넘기지 않아 항상 undefined다. 동작을 바꾸지 않으려고 그대로 둔다(FE-15).
const SubMenuButton = styled.button<{ active?: boolean; $active?: boolean }>`
  background: ${props => (props.active ? 'var(--primary)' : 'transparent')};
  color: ${props => (props.active ? 'white' : 'var(--text)')};
  border: 2px solid ${props => (props.active ? 'transparent' : 'var(--border)')};
  border-radius: var(--radius-lg);
  padding: 0.875rem 1.5rem;
  font-size: 1rem;
  font-weight: 600;
  cursor: pointer;
  transition: var(--transition);
  box-shadow: ${props => (props.$active ? 'var(--shadow-lg)' : 'none')};
  min-width: 140px;
  text-align: center;
  position: relative;
  overflow: hidden;

  &::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    background: rgba(255, 255, 255, 0.1);
    transform: translateX(-100%);
    transition: 0.6s;
  }

  &:hover::before {
    transform: translateX(100%);
  }

  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--shadow-lg);
    ${props =>
      !props.active &&
      `
      border-color: var(--primary);
      color: var(--primary);
      background: rgba(0, 123, 255, 0.05);
    `}
  }

  &:active {
    transform: translateY(0);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
    transform: none;
    filter: grayscale(0.2);
  }

  @media (max-width: 768px) {
    min-width: auto;
    width: 100%;
    padding: 0.75rem 0.5rem;
  }
`

export type SidebarMenuKey = 'bookstore/add' | 'wanted' | 'mybookstore' | 'chat'

export interface SidebarMenuProps {
  active: SidebarMenuKey
  onMenuClick: (menu: SidebarMenuKey) => void
}

interface SidebarMenuItem {
  key: SidebarMenuKey
  label: string
  disabled?: boolean
  title?: string
}

const SidebarMenu = ({ active, onMenuClick }: SidebarMenuProps) => {
  const { t } = useTranslation()
  const { user } = useContext(AuthCtx)

  const menus: SidebarMenuItem[] = [
    {
      key: 'bookstore/add',
      label: t('sidebar.sellBook'),
      disabled: !user?.studentVerified,
      title: !user?.studentVerified ? t('noPermission') : undefined
    },
    { key: 'wanted', label: t('sidebar.wantedBoard') },
    { key: 'mybookstore', label: t('sidebar.myBookstore') },
    { key: 'chat', label: t('sidebar.chat') }
  ]

  return (
    <Sidebar>
      <SubMenuContainer>
        {menus.map(menu => (
          <SubMenuButton
            key={menu.key}
            $active={active === menu.key}
            onClick={() => onMenuClick(menu.key)}
            disabled={menu.disabled}
            title={menu.title}>
            {menu.label}
          </SubMenuButton>
        ))}
      </SubMenuContainer>
    </Sidebar>
  )
}

/** 사이드 메뉴와 본문을 나란히 둔다. 모바일에서는 메뉴를 본문 위로 옮긴다. */
export const PageWrapper = styled.div`
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  width: 100%;

  @media (max-width: 768px) {
    flex-direction: column;
  }
`

export const MainContent = styled.div`
  flex: 1;
  min-width: 0;
  padding: 4rem 0 2rem 0; // 적절한 상단 패딩 추가
  width: 100%;

  @media (max-width: 768px) {
    padding-top: 1rem;
  }
`

export default SidebarMenu
