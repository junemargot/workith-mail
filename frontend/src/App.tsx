import { useEffect, useState } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import ErrorBoundary from './components/ErrorBoundary'
import Layout from './components/Layout'
// Components
import LoadingSpinner from './components/ui/LoadingSpinner'
import AuthCallbackPage from './pages/AuthCallbackPage'
import ComposePage from './pages/ComposePage'
import DashboardPage from './pages/DashboardPage'
import FiltersPage from './pages/FiltersPage'
// Pages
import LoginPage from './pages/LoginPage'
import AuthCallbackPage from './pages/AuthCallbackPage'
import MailboxPage from './pages/MailboxPage'
import MessageDetailPage from './pages/MessageDetailPage'
import NotificationsPage from './pages/NotificationsPage'
import SignaturesPage from './pages/SignaturesPage'
import TemplatesPage from './pages/TemplatesPage'
import { useAuthStore } from './stores/authStore'

function App() {
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated)
  const isLoading = useAuthStore((state) => state.isLoading)
  const user = useAuthStore((state) => state.user)
  const initializeAuth = useAuthStore((state) => state.initializeAuth)
  const [authInitialized, setAuthInitialized] = useState(false)

  useEffect(() => {
    const initialize = async () => {
      console.log('[App] Initializing auth...')
      try {
        await initializeAuth()
        console.log('[App] Auth initialized. User:', !!user, 'isAuthenticated:', isAuthenticated)
      } catch (error) {
        console.error('[App] Auth initialization failed:', error)
      } finally {
        setAuthInitialized(true)
      }
    }

    initialize()
  }, []) // 빈 배열로 변경 - 컴포넌트 마운트 시 한 번만 실행

  // 디버깅 로그 추가
  console.log('[App] Render state:', {
    authInitialized,
    isLoading,
    isAuthenticated,
    hasUser: !!user,
  })

  // 인증 초기화 중이거나 로딩 중일 때 로딩 스피너 표시
  if (!authInitialized || isLoading) {
    console.log(
      '[App] Showing loading spinner - authInitialized:',
      authInitialized,
      'isLoading:',
      isLoading
    )
    return (
      <div className="flex min-h-screen items-center justify-center">
        <LoadingSpinner size="large" />
      </div>
    )
  }

  // 인증되지 않은 경우 로그인 페이지와 OAuth 콜백 페이지만 표시
  if (!isAuthenticated) {
    return (
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/auth/callback" element={<AuthCallbackPage />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    )
  }

  // 인증된 경우 Layout과 함께 모든 페이지 표시
  return (
    <ErrorBoundary>
      <Layout>
        <Routes>
          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          <Route path="/login" element={<Navigate to="/dashboard" replace />} />
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/mailbox/:folder" element={<MailboxPage />} />
          <Route path="/compose" element={<ComposePage />} />
          <Route path="/message/:messageId" element={<MessageDetailPage />} />
          <Route path="/filters" element={<FiltersPage />} />
          <Route path="/notifications" element={<NotificationsPage />} />
          <Route path="/templates" element={<TemplatesPage />} />
          <Route path="/signatures" element={<SignaturesPage />} />
          <Route path="*" element={<Navigate to="/dashboard" replace />} />
        </Routes>
      </Layout>
    </ErrorBoundary>
  )
}

export default App
