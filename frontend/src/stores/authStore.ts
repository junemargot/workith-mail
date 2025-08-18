import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import api from '../services/api/index'
import { extractErrorMessage, logError } from '../utils/errorHandler'

export interface User {
  id: string
  email: string
  name: string
  avatarUrl?: string
  role?: string
  status?: string
  department?: string
  position?: string
}

interface AuthState {
  user: User | null
  token: string | null
  refreshToken: string | null
  isAuthenticated: boolean
  isLoading: boolean
  error: string | null
}

interface AuthActions {
  loginWithGoogle: () => void
  mockLogin: (email: string, name: string) => Promise<void>
  logout: () => Promise<void>
  refreshAuth: () => Promise<void>
  checkAuthStatus: () => Promise<void>
  initializeAuth: () => void
  clearError: () => void
  setAuthTokens: (accessToken: string, refreshToken: string) => void
}

export type AuthStore = AuthState & AuthActions

export const useAuthStore = create<AuthStore>()(
  persist(
    (set, get) => ({
      // State
      user: null,
      token: null,
      refreshToken: null,
      isAuthenticated: false,
      isLoading: false,
      error: null,

      // Actions
      loginWithGoogle: () => {
        api.auth.initiateGoogleLogin()
      },

      mockLogin: async (email: string, name: string) => {
        set({ isLoading: true, error: null })

        try {
          // 1. Mock login으로 토큰 받기
          const tokenData = await api.auth.mockLogin({ email, name })

          console.log('[Mock Login] Token response received:', {
            hasToken: !!tokenData.accessToken,
            hasRefreshToken: !!tokenData.refreshToken,
            expiresIn: tokenData.expiresIn,
          })

          // 2. 토큰을 state에 설정하고 localStorage에 저장 대기
          set({
            token: tokenData.accessToken,
            refreshToken: tokenData.refreshToken,
            isAuthenticated: false, // 아직 사용자 정보를 가져오지 않았으므로 false
            isLoading: true, // 여전히 로딩 중
            error: null,
          })

          // 3. state 업데이트가 완료되도록 짧은 대기
          await new Promise(resolve => setTimeout(resolve, 100))

          // 4. 설정된 토큰으로 사용자 정보 조회
          console.log('[Mock Login] Fetching user info from /auth/me...')
          const userData = await api.auth.getMe()

          console.log('[Mock Login] User data received:', userData)

          // 5. 토큰과 사용자 정보 모두 포함하여 최종 상태 업데이트
          set({
            user: userData,
            token: tokenData.accessToken,
            refreshToken: tokenData.refreshToken,
            isAuthenticated: true,
            isLoading: false,
            error: null,
          })

          console.log('[Mock Login] Authentication completed successfully')
        } catch (error) {
          logError(error, 'Mock Login')

          const errorMessage = extractErrorMessage(error)

          set({
            user: null,
            token: null,
            refreshToken: null,
            isAuthenticated: false,
            isLoading: false,
            error: errorMessage,
          })

          throw new Error(errorMessage)
        }
      },

      logout: async () => {
        try {
          // 서버에 로그아웃 요청
          await api.auth.logout()
        } catch (error) {
          logError(error, '로그아웃 API 호출')
        } finally {
          // 상태 초기화
          set({
            user: null,
            token: null,
            refreshToken: null,
            isAuthenticated: false,
            error: null,
          })

          // 페이지를 완전히 새로고침하여 모든 상태 초기화
          window.location.href = '/login'
        }
      },

      refreshAuth: async () => {
        const { refreshToken } = get()
        if (!refreshToken) {
          throw new Error('No refresh token available')
        }

        try {
          const tokenData = await api.auth.refreshToken(refreshToken)

          set({
            token: tokenData.accessToken,
            refreshToken: tokenData.refreshToken || refreshToken,
            error: null,
          })
        } catch (error) {
          set({
            user: null,
            token: null,
            refreshToken: null,
            isAuthenticated: false,
            error: null,
          })
          throw error
        }
      },

      checkAuthStatus: async () => {
        const { token } = get()

        console.log('[checkAuthStatus] Starting with token:', !!token)

        // 토큰이 없으면 인증되지 않은 상태로 처리
        if (!token) {
          console.log('[checkAuthStatus] No token found, setting unauthenticated')
          set({
            user: null,
            isAuthenticated: false,
            isLoading: false,
            error: null,
          })
          return
        }

        set({ isLoading: true })

        try {
          const userData = await api.auth.getMe()

          console.log('[checkAuthStatus] User data received:', userData)

          set({
            user: userData,
            isAuthenticated: true,
            isLoading: false,
            error: null,
          })
        } catch (error) {
          logError(error, 'checkAuthStatus')

          // 401 에러면 토큰이 유효하지 않으므로 로그아웃 처리
          const errorMessage = extractErrorMessage(error)
          if (errorMessage.includes('인증이 필요합니다')) {
            console.log('[checkAuthStatus] 401 error, clearing auth')
            set({
              user: null,
              token: null,
              refreshToken: null,
              isAuthenticated: false,
              isLoading: false,
              error: null,
            })
          } else {
            // 다른 에러의 경우 토큰은 유지하고 로딩만 false로
            console.log('[checkAuthStatus] Non-401 error, keeping tokens')
            set({
              isLoading: false,
              error: errorMessage,
            })
          }
        }
      },

      initializeAuth: async () => {
        const state = get()
        
        // 이미 인증되어 있고 사용자 정보가 있으면 다시 확인하지 않음
        if (state.isAuthenticated && state.user && state.token) {
          console.log('[initializeAuth] Already authenticated, skipping check')
          return
        }
        
        // 페이지 로드 시 인증 상태 확인
        console.log('[initializeAuth] Checking auth status...')
        await get().checkAuthStatus()
      },

      clearError: () => {
        set({ error: null })
      },

      setAuthTokens: (accessToken: string, refreshToken: string) => {
        console.log('[AuthStore] Setting auth tokens')
        set({
          token: accessToken,
          refreshToken: refreshToken,
          isAuthenticated: false, // 사용자 정보를 아직 가져오지 않았으므로
          error: null,
        })
      },
    }),
    {
      name: 'auth-storage',
      partialize: (state) => ({
        user: state.user,
        token: state.token,
        refreshToken: state.refreshToken,
        isAuthenticated: state.isAuthenticated,
      }),
    }
  )
)
