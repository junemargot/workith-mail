import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { authApi } from '../services/api'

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
        authApi.initiateGoogleLogin()
      },

      mockLogin: async (email: string, name: string) => {
        set({ isLoading: true, error: null })
        
        try {
          // 1. Mock login으로 토큰 받기
          const loginResponse = await authApi.mockLogin({ email, name })
          const { data: tokenData } = loginResponse.data
          
          console.log('[Mock Login] Token response received:', {
            hasToken: !!tokenData.accessToken,
            hasRefreshToken: !!tokenData.refreshToken,
            expiresIn: tokenData.expiresIn
          })
          
          // 2. 토큰을 임시로 state에 설정 (사용자 정보 조회를 위해)
          set({
            token: tokenData.accessToken,
            refreshToken: tokenData.refreshToken,
            isAuthenticated: false, // 아직 사용자 정보를 가져오지 않았으므로 false
            isLoading: true, // 여전히 로딩 중
            error: null
          })
          
          // 3. 설정된 토큰으로 사용자 정보 조회
          console.log('[Mock Login] Fetching user info from /auth/me...')
          const userResponse = await authApi.getMe()
          const userData = userResponse.data.data || userResponse.data
          
          console.log('[Mock Login] User data received:', userData)
          
          // 4. 토큰과 사용자 정보 모두 포함하여 최종 상태 업데이트
          set({
            user: userData,
            token: tokenData.accessToken,
            refreshToken: tokenData.refreshToken,
            isAuthenticated: true,
            isLoading: false,
            error: null
          })
          
          console.log('[Mock Login] Authentication completed successfully')
        } catch (error: any) {
          console.error('[Mock Login] Error:', error)
          
          // 토큰은 받았지만 사용자 정보 조회에 실패한 경우와 토큰 자체를 받지 못한 경우 구분
          const errorMessage = error.response?.data?.message || '로그인에 실패했습니다.'
          
          set({
            user: null,
            token: null,
            refreshToken: null,
            isAuthenticated: false,
            isLoading: false,
            error: errorMessage
          })
          
          throw new Error(errorMessage)
        }
      },

      logout: async () => {
        try {
          // 서버에 로그아웃 요청
          await authApi.logout()
        } catch (error) {
          console.error('로그아웃 API 호출 실패:', error)
        } finally {
          // 상태 초기화
          set({
            user: null,
            token: null,
            refreshToken: null,
            isAuthenticated: false,
            error: null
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
          const response = await authApi.refreshToken(refreshToken)
          const { data } = response.data
          
          set({
            token: data.accessToken,
            refreshToken: data.refreshToken || refreshToken,
            error: null
          })
        } catch (error) {
          set({
            user: null,
            token: null,
            refreshToken: null,
            isAuthenticated: false,
            error: null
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
            error: null
          })
          return
        }
        
        set({ isLoading: true })
        
        try {
          const response = await authApi.getMe()
          const userData = response.data.data || response.data
          
          console.log('[checkAuthStatus] User data received:', userData)
          
          set({
            user: userData,
            isAuthenticated: true,
            isLoading: false,
            error: null
          })
        } catch (error: any) {
          console.error('[checkAuthStatus] Error:', error)
          
          // 401 에러면 토큰이 유효하지 않으므로 로그아웃 처리
          if (error.response?.status === 401) {
            console.log('[checkAuthStatus] 401 error, clearing auth')
          }
          
          set({
            user: null,
            token: null,
            refreshToken: null,
            isAuthenticated: false,
            isLoading: false,
            error: null
          })
        }
      },

      initializeAuth: async () => {
        // 페이지 로드 시 인증 상태 확인
        await get().checkAuthStatus()
      },

      clearError: () => {
        set({ error: null })
      }
    }),
    {
      name: 'auth-storage',
      partialize: (state) => ({
        user: state.user,
        token: state.token,
        refreshToken: state.refreshToken,
        isAuthenticated: state.isAuthenticated
      })
    }
  )
)