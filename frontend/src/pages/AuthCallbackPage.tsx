import { useEffect } from 'react'
import toast from 'react-hot-toast'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useAuthTranslation } from '../hooks/useTranslation'
import { useAuthStore } from '../stores/authStore'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import { useAuthStore } from '../stores/authStore'

export default function AuthCallbackPage() {
  const navigate = useNavigate()
  const { t: tAuth } = useAuthTranslation()
  const [searchParams] = useSearchParams()
  const { setAuthTokens, checkAuthStatus } = useAuthStore()

  useEffect(() => {
    const handleCallback = async () => {
      try {
        // URL 쿼리 파라미터에서 토큰 추출
        const accessToken = searchParams.get('token')
        const refreshToken = searchParams.get('refreshToken')
        const error = searchParams.get('error')

        console.log('[AuthCallback] Processing OAuth2 callback')
        console.log('[AuthCallback] Has access token:', !!accessToken)
        console.log('[AuthCallback] Has refresh token:', !!refreshToken)
        console.log('[AuthCallback] Error:', error)

        // 에러가 있는 경우 처리
        if (error) {
          console.error('[AuthCallback] OAuth2 error:', error)
          toast.error(tAuth('loginError', { error }))
          navigate('/login')
          return
        }

        // 토큰이 없는 경우
        if (!accessToken || !refreshToken) {
          console.error('[AuthCallback] Missing tokens')
          toast.error(tAuth('noAuthInfo'))
          navigate('/login')
          return
        }

        // 토큰을 store에 저장
        console.log('[AuthCallback] Setting auth tokens')
        setAuthTokens(accessToken, refreshToken)

        // 성공 메시지 표시
        toast.success(tAuth('loginSuccess'))

        // 대시보드로 리다이렉트 (사용자 정보는 대시보드에서 가져옴)
        console.log('[AuthCallback] Redirecting to dashboard')
        navigate('/dashboard', { replace: true })

        // 백그라운드에서 사용자 정보 가져오기 (옵션)
        setTimeout(() => {
          console.log('[AuthCallback] Fetching user info in background')
          checkAuthStatus().catch((err) => {
            console.error('[AuthCallback] Background auth check failed:', err)
          })
        }, 500)
      } catch (error) {
        console.error('[AuthCallback] Error processing callback:', error)
        toast.error(tAuth('processingError'))
        navigate('/login')
      }
    }

    handleCallback()
  }, [searchParams, navigate, setAuthTokens, checkAuthStatus])

  return (
    <div className="min-h-screen bg-gray-50 flex flex-col justify-center py-12 sm:px-6 lg:px-8">
      <div className="sm:mx-auto sm:w-full sm:max-w-md">
        <div className="text-center">
          <LoadingSpinner size="large" />
          <h2 className="mt-6 text-center text-2xl font-bold text-gray-900">
            {tAuth('processing')}
          </h2>
          <p className="mt-2 text-center text-sm text-gray-600">
                          {tAuth('pleaseWait')}
          </p>
        </div>
      </div>
    </div>
  )
}
