import { useState } from 'react'
import toast from 'react-hot-toast'
import { useNavigate } from 'react-router-dom'
import { useAuthTranslation, useCommonTranslation } from '../hooks/useTranslation'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import { useAuthStore } from '../stores/authStore'

export default function LoginPage() {
  const navigate = useNavigate()
  const { t: tAuth } = useAuthTranslation()
  const { t: tCommon } = useCommonTranslation()
  const loginWithGoogle = useAuthStore((state) => state.loginWithGoogle)
  const mockLogin = useAuthStore((state) => state.mockLogin)
  const isLoading = useAuthStore((state) => state.isLoading)
  const [email, setEmail] = useState('')
  const [name, setName] = useState('')

  const handleGoogleLogin = () => {
    try {
      console.log('[LoginPage] Google login button clicked')
      loginWithGoogle()
      console.log('[LoginPage] loginWithGoogle called successfully')
    } catch (error) {
      console.error('[LoginPage] Error during Google login:', error)
      toast.error(tAuth('oauthError'))
    }
  }

  const handleMockLogin = async () => {
    if (!email || !name) {
      toast.error(tAuth('emailNameRequired'))
      return
    }

    try {
      console.log('[LoginPage] Attempting mock login...')
      await mockLogin(email, name)
      console.log('[LoginPage] Mock login successful')
      
      // 로그인 성공 메시지
      toast.success(tAuth('loginSuccess'))
      
      // 상태 업데이트가 완료되도록 짧은 대기
      setTimeout(() => {
        console.log('[LoginPage] Navigating to dashboard...')
        navigate('/dashboard', { replace: true })
      }, 100)
    } catch (error) {
      console.error('[LoginPage] Mock login failed:', error)
      toast.error(tAuth('loginError'))
    }
  }

  return (
    <div className="flex min-h-screen flex-col justify-center bg-gray-50 py-12 sm:px-6 lg:px-8">
      <div className="sm:mx-auto sm:w-full sm:max-w-md">
        <div className="flex justify-center">
          <div className="flex h-12 w-auto items-center font-bold text-2xl text-primary">
            📧 Workith Mail
          </div>
        </div>
        <h2 className="mt-6 text-center font-extrabold text-3xl text-gray-900">{tAuth('title')}</h2>
        <p className="mt-2 text-center text-gray-600 text-sm">{tAuth('subtitle')}</p>
      </div>

      <div className="mt-8 sm:mx-auto sm:w-full sm:max-w-md">
        <div className="bg-white px-4 py-8 shadow sm:rounded-lg sm:px-10">
          <div className="mb-6 text-center">
            <p className="text-gray-600 text-sm">{tAuth('googleLoginDesc')}</p>
          </div>

          <div>
            <button
              type="button"
              onClick={handleGoogleLogin}
              disabled={isLoading}
              className="inline-flex w-full items-center justify-center rounded-md border border-gray-300 bg-white px-4 py-3 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {isLoading ? (
                <LoadingSpinner size="small" className="mr-2" />
              ) : (
                <svg className="mr-3 h-5 w-5" viewBox="0 0 24 24">
                  <path
                    fill="#4285F4"
                    d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"
                  />
                  <path
                    fill="#34A853"
                    d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"
                  />
                  <path
                    fill="#FBBC05"
                    d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"
                  />
                  <path
                    fill="#EA4335"
                    d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"
                  />
                </svg>
              )}
              {tAuth('googleLogin')}
            </button>
          </div>

          {/* 개발용 Mock 로그인 */}
          <div className="mt-6 border-gray-200 border-t pt-6">
            <div className="mb-4 text-center">
              <p className="font-medium text-gray-700 text-sm">{tAuth('mockLogin')}</p>
            </div>
            <div className="space-y-4">
              <div>
                <input
                  type="email"
                  placeholder={tAuth('emailPlaceholder')}
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className="block w-full rounded-md border border-gray-300 px-3 py-2 placeholder-gray-400 shadow-sm focus:border-blue-500 focus:outline-none focus:ring-blue-500"
                />
              </div>
              <div>
                <input
                  type="text"
                  placeholder={tAuth('namePlaceholder')}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  className="block w-full rounded-md border border-gray-300 px-3 py-2 placeholder-gray-400 shadow-sm focus:border-blue-500 focus:outline-none focus:ring-blue-500"
                />
              </div>
              <button
                type="button"
                onClick={handleMockLogin}
                disabled={isLoading}
                className="flex w-full justify-center rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white shadow-sm hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {isLoading ? <LoadingSpinner size="small" /> : tAuth('mockLoginButton')}
              </button>
            </div>
          </div>

          <div className="mt-6 text-center">
            <p className="text-gray-500 text-xs">
              {tAuth('termsNotice')}
            </p>
          </div>
        </div>
      </div>
    </div>
  )
}
