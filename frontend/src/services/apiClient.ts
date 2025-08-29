/**
 * Axios 기반 HTTP 클라이언트 설정
 *
 * 이 파일은 Axios 인스턴스를 생성하고 인터셉터를 설정합니다.
 * 실제 API 메서드들은 /services/api/index.ts에 정의되어 있습니다.
 */

import axios, { type AxiosInstance } from 'axios'
import toast from 'react-hot-toast'
import { useAuthStore } from '../stores/authStore'
import { handleApiError } from '../utils/errorHandler'
import i18next from 'i18next'

/**
 * Axios 클라이언트 인스턴스 생성
 *
 * 토큰 관리, 에러 처리, 자동 재시도 등의 기능을 포함합니다.
 */
const createApiClient = (): AxiosInstance => {
  const client = axios.create({
    baseURL: '/api/v1', // Vite proxy를 통해 요청 (프론트엔드 포트 사용)
    timeout: 10000,
    headers: {
      'Content-Type': 'application/json',
    },
    withCredentials: true,
  })

  // Request interceptor - 모든 요청에 토큰 추가
  client.interceptors.request.use(
    (config) => {
      // Zustand store에서 토큰 가져오기 (persist 미들웨어가 localStorage와 동기화)
      const authState = useAuthStore.getState()
      const token = authState.token

      // 디버깅을 위한 로그
      console.log(`[API Request] ${config.method?.toUpperCase()} ${config.url}`, {
        hasToken: !!token,
        tokenPreview: token ? `${token.substring(0, 20)}...` : null,
        isAuthenticated: authState.isAuthenticated,
      })

      if (token) {
        config.headers.Authorization = `Bearer ${token}`
      }

      return config
    },
    (error) => Promise.reject(error)
  )

  // Response interceptor - 401 에러 시 토큰 갱신, 전역 에러 처리
  client.interceptors.response.use(
    (response) => response,
    async (error) => {
      const originalRequest = error.config
      const authStore = useAuthStore.getState()

      // /auth 경로는 토큰 갱신 로직을 건너뜀
      if (originalRequest.url?.includes('/auth/')) {
        return Promise.reject(error)
      }

      // 401 에러이고, 재시도하지 않은 경우에만 토큰 갱신 시도
      if (error.response?.status === 401 && !originalRequest._retry) {
        const refreshToken = authStore.refreshToken

        if (refreshToken) {
          originalRequest._retry = true

          try {
            await authStore.refreshAuth()
            // store에서 새 토큰 가져오기
            const newToken = useAuthStore.getState().token
            if (newToken) {
              originalRequest.headers.Authorization = `Bearer ${newToken}`
              return client(originalRequest)
            }
          } catch (refreshError) {
            console.error('Token refresh failed:', refreshError)
            // 토큰 갱신 실패 시 로그아웃 처리
            if (!originalRequest.url?.includes('/auth/logout')) {
              authStore.logout()
              toast.error(handleApiError(refreshError, i18next.t('common:sessionExpired')))
            }
            return Promise.reject(refreshError)
          }
        }
      }

      // Global error handling
      if (error.response?.status >= 500) {
        toast.error(handleApiError(error))
      }

      return Promise.reject(error)
    }
  )

  return client
}

/**
 * 싱글톤 Axios 클라이언트 인스턴스
 *
 * 이 인스턴스는 애플리케이션 전체에서 공유됩니다.
 * API 서비스들은 이 인스턴스를 사용하여 HTTP 요청을 보냅니다.
 */
export const apiClient = createApiClient()

export default apiClient
