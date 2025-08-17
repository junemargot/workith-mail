/**
 * 타입 안전성이 보장된 인증 API 서비스
 *
 * OpenAPI 스펙에서 자동 생성된 타입들을 사용하여
 * 완전한 타입 안전성을 제공하는 인증 관련 API 클라이언트입니다.
 *
 * 지원하는 기능:
 * - Google OAuth2.0 로그인
 * - 개발용 Mock 로그인
 * - JWT 토큰 갱신
 * - 로그아웃
 * - 현재 사용자 정보 조회
 */

import type { TokenInfo } from '@/types/generated/common'
import type { UserDto } from '@/types/generated/models'
import { TypedApiClient } from './index'

/**
 * 개발용 Mock 로그인 요청 타입
 */
export interface MockLoginRequest {
  email: string
  name: string
}

/**
 * 토큰 갱신 요청 타입
 */
export interface RefreshTokenRequest {
  refreshToken: string
}

/**
 * 인증 API 서비스 클래스
 * OpenAPI operations를 기반으로 한 타입 안전한 인증 API 제공
 */
class AuthApiService {
  /**
   * Google OAuth2 로그인을 시작합니다.
   * 브라우저를 백엔드 OAuth2 엔드포인트로 리다이렉션합니다.
   */
  initiateGoogleLogin(): void {
    // 환경에 따라 적절한 OAuth URL 설정
    const hostname = window.location.hostname
    const protocol = window.location.protocol
    
    console.log('[OAuth Debug] Current hostname:', hostname)
    console.log('[OAuth Debug] Current protocol:', protocol)
    
    let oauthUrl: string
    
    if (hostname === 'localhost') {
      // 로컬 개발 환경 - 백엔드로 직접 연결
      oauthUrl = 'http://localhost:8082/oauth2/authorization/google'
      console.log('[OAuth Debug] Using localhost URL:', oauthUrl)
    } else {
      // dev/prod 환경 - Spring Security OAuth2 표준 경로 사용
      // /api/v1 접두사 없이 직접 /oauth2로 연결
      oauthUrl = `${protocol}//${hostname}/oauth2/authorization/google`
      console.log('[OAuth Debug] Using production URL:', oauthUrl)
    }
    
    console.log('[OAuth Debug] Redirecting to:', oauthUrl)
    window.location.href = oauthUrl
  }

  /**
   * 개발용 목 로그인을 수행합니다.
   * 실제 OAuth2 없이 테스트용 사용자로 로그인할 수 있습니다.
   *
   * @param loginData 로그인 정보
   * @returns Promise<TokenInfo> JWT 토큰 정보
   */
  async mockLogin(loginData: MockLoginRequest): Promise<TokenInfo> {
    return TypedApiClient.post<TokenInfo, MockLoginRequest>('/auth/mock-login', loginData)
  }

  /**
   * 현재 사용자의 로그아웃을 수행합니다.
   * 서버에서 세션을 무효화하고 토큰을 폐기합니다.
   *
   * @returns Promise<void>
   */
  async logout(): Promise<void> {
    // operations['logout']의 응답이 void이므로 TypedApiClient.delete 사용
    return TypedApiClient.delete('/auth/logout')
  }

  /**
   * 리프레시 토큰을 사용하여 새로운 액세스 토큰을 발급받습니다.
   * 액세스 토큰이 만료되었을 때 자동으로 호출됩니다.
   *
   * @param refreshToken 리프레시 토큰
   * @returns Promise<TokenInfo> 새로운 JWT 토큰 정보
   */
  async refreshToken(refreshToken: string): Promise<TokenInfo> {
    const request: RefreshTokenRequest = { refreshToken }
    return TypedApiClient.post<TokenInfo, RefreshTokenRequest>('/auth/refresh', request)
  }

  /**
   * 현재 인증된 사용자의 정보를 조회합니다.
   * JWT 토큰을 통해 사용자 정보를 반환합니다.
   *
   * @returns Promise<UserDto> 현재 사용자 정보
   *
   * @example
   * ```typescript
   * const user = await authApiService.getCurrentUser()
   * console.log(user.email, user.name, user.role)
   * ```
   */
  async getCurrentUser(): Promise<UserDto> {
    // operations['getCurrentUser']와 일치하는 응답 타입 사용
    return TypedApiClient.get<UserDto>('/auth/me')
  }

  /**
   * 현재 사용자 정보를 조회합니다. (getCurrentUser의 별칭)
   * Zustand store에서 사용하기 위한 편의 메서드입니다.
   *
   * @returns Promise<UserDto> 현재 사용자 정보
   */
  async getMe(): Promise<UserDto> {
    return this.getCurrentUser()
  }

  /**
   * 사용자의 인증 상태를 확인합니다.
   * 토큰의 유효성을 검증하고 사용자 정보를 반환합니다.
   *
   * @returns Promise<boolean> 인증 상태 (true: 인증됨, false: 인증되지 않음)
   */
  async checkAuthStatus(): Promise<boolean> {
    try {
      await this.getCurrentUser()
      return true
    } catch (_error) {
      // 401, 403 등의 에러는 인증되지 않음을 의미
      return false
    }
  }

  /**
   * 토큰의 만료 시간을 확인합니다.
   * JWT 토큰을 디코딩하여 만료 시간을 반환합니다.
   *
   * @param token JWT 액세스 토큰
   * @returns number | null 만료 시간 (Unix timestamp) 또는 null (유효하지 않은 토큰)
   */
  getTokenExpiration(token: string): number | null {
    try {
      // JWT 토큰의 payload 부분을 디코딩
      const payload = JSON.parse(atob(token.split('.')[1]))
      return payload.exp ? payload.exp * 1000 : null // 밀리초로 변환
    } catch (error) {
      console.warn('Invalid JWT token:', error)
      return null
    }
  }

  /**
   * 토큰이 만료되었는지 확인합니다.
   * 현재 시간과 토큰의 만료 시간을 비교합니다.
   *
   * @param token JWT 액세스 토큰
   * @param bufferTimeMs 만료 전 미리 갱신할 시간 (밀리초, 기본값: 5분)
   * @returns boolean 만료 여부 (true: 만료됨, false: 유효함)
   */
  isTokenExpired(token: string, bufferTimeMs: number = 5 * 60 * 1000): boolean {
    const expirationTime = this.getTokenExpiration(token)
    if (!expirationTime) {
      return true // 만료 시간을 읽을 수 없으면 만료된 것으로 간주
    }

    const currentTime = Date.now()
    return currentTime >= expirationTime - bufferTimeMs
  }

  /**
   * 토큰에서 사용자 ID를 추출합니다.
   * JWT 토큰의 payload에서 사용자 식별 정보를 반환합니다.
   *
   * @param token JWT 액세스 토큰
   * @returns string | null 사용자 ID 또는 null (유효하지 않은 토큰)
   */
  getUserIdFromToken(token: string): string | null {
    try {
      const payload = JSON.parse(atob(token.split('.')[1]))
      return payload.sub || payload.userId || null
    } catch (error) {
      console.warn('Cannot extract user ID from token:', error)
      return null
    }
  }
}

/**
 * 인증 API 서비스 인스턴스
 * 애플리케이션 전체에서 사용할 수 있는 싱글톤 인스턴스
 */
export const authApiService = new AuthApiService()

/**
 * 기본 내보내기 (하위 호환성을 위해 유지)
 */
export default authApiService

/**
 * 타입 내보내기 (중복 export 제거)
 */
