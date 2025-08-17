import { create } from 'zustand'
import { devtools } from 'zustand/middleware'
import * as signatureApi from '../services/signatureApi'
import { useAuthStore } from './authStore'
import { extractErrorMessage, logError } from '../utils/errorHandler'

interface SignatureStore {
  // 상태
  signatures: signatureApi.MailSignature[]
  currentSignature: signatureApi.MailSignature | null
  defaultSignature: signatureApi.MailSignature | null
  isLoading: boolean
  error: string | null

  // 액션
  loadSignatures: () => Promise<void>
  loadSignaturesByType: (signatureType: 'PERSONAL' | 'BUSINESS') => Promise<void>
  loadDefaultSignature: () => Promise<void>
  loadSignature: (signatureId: string) => Promise<void>

  createSignature: (
    data: signatureApi.CreateSignatureRequest
  ) => Promise<signatureApi.MailSignature>
  updateSignature: (signatureId: string, data: signatureApi.CreateSignatureRequest) => Promise<void>
  deleteSignature: (signatureId: string) => Promise<void>
  setDefaultSignature: (signatureId: string) => Promise<void>
  duplicateSignature: (signatureId: string) => Promise<signatureApi.MailSignature>

  // 유틸리티
  clearError: () => void
  getSignatureById: (signatureId: string) => signatureApi.MailSignature | undefined
}

export const useSignatureStore = create<SignatureStore>()(
  devtools(
    (set, get) => ({
      // 초기 상태
      signatures: [],
      currentSignature: null,
      defaultSignature: null,
      isLoading: false,
      error: null,

      // 서명 목록 로드
      loadSignatures: async () => {
        // 토큰이 없으면 실행하지 않음
        const token = useAuthStore.getState().token
        if (!token) {
          console.log('No token available, skipping signature load')
          return
        }

        try {
          set({ isLoading: true, error: null })
          const signatures = await signatureApi.getSignatures()
          set({ signatures: signatures || [], isLoading: false })
        } catch (error) {
          logError(error, '서명 로드')
          set({
            error: extractErrorMessage(error),
            isLoading: false,
          })
        }
      },

      // 타입별 서명 목록 로드
      loadSignaturesByType: async (signatureType: 'PERSONAL' | 'BUSINESS') => {
        try {
          set({ isLoading: true, error: null })
          const signatures = await signatureApi.getSignaturesByType(signatureType)
          set({ signatures: signatures || [], isLoading: false })
        } catch (error) {
          logError(error, '서명 로드')
          set({
            error: extractErrorMessage(error),
            isLoading: false,
          })
        }
      },

      // 기본 서명 로드
      loadDefaultSignature: async () => {
        // 토큰이 없으면 실행하지 않음
        const token = useAuthStore.getState().token
        if (!token) {
          console.log('No token available, skipping default signature load')
          return
        }

        try {
          set({ isLoading: true, error: null })
          const defaultSignature = await signatureApi.getDefaultSignature()
          set({ defaultSignature, isLoading: false })
        } catch (error) {
          logError(error, '기본 서명 로드')
          set({
            error: extractErrorMessage(error),
            isLoading: false,
          })
        }
      },

      // 서명 상세 로드
      loadSignature: async (signatureId: string) => {
        try {
          set({ isLoading: true, error: null })
          const signature = await signatureApi.getSignature(signatureId)
          set({ currentSignature: signature, isLoading: false })
        } catch (error) {
          logError(error, '서명 로드')
          set({
            error: extractErrorMessage(error),
            isLoading: false,
          })
        }
      },

      // 서명 생성
      createSignature: async (data: signatureApi.CreateSignatureRequest) => {
        try {
          set({ isLoading: true, error: null })
          const newSignature = await signatureApi.createSignature(data)

          set((state) => ({
            signatures: [newSignature, ...state.signatures],
            // 첫 번째 서명이거나 기본 서명으로 설정된 경우 defaultSignature 업데이트
            defaultSignature: newSignature.isDefault ? newSignature : state.defaultSignature,
            isLoading: false,
          }))

          return newSignature
        } catch (error) {
          logError(error, '서명 생성')
          const errorMessage = extractErrorMessage(error)
          set({ error: errorMessage, isLoading: false })
          throw new Error(errorMessage)
        }
      },

      // 서명 수정
      updateSignature: async (signatureId: string, data: signatureApi.CreateSignatureRequest) => {
        try {
          set({ isLoading: true, error: null })
          const updatedSignature = await signatureApi.updateSignature(signatureId, data)

          set((state) => ({
            signatures: state.signatures.map((signature) =>
              signature.id === signatureId ? updatedSignature : signature
            ),
            currentSignature:
              state.currentSignature?.id === signatureId
                ? updatedSignature
                : state.currentSignature,
            defaultSignature:
              state.defaultSignature?.id === signatureId
                ? updatedSignature
                : state.defaultSignature,
            isLoading: false,
          }))
        } catch (error) {
          logError(error, '서명 수정')
          const errorMessage = extractErrorMessage(error)
          set({ error: errorMessage, isLoading: false })
          throw new Error(errorMessage)
        }
      },

      // 서명 삭제
      deleteSignature: async (signatureId: string) => {
        try {
          set({ isLoading: true, error: null })
          await signatureApi.deleteSignature(signatureId)

          set((state) => {
            const deletedSignature = state.signatures.find((s) => s.id === signatureId)
            const newSignatures = state.signatures.filter(
              (signature) => signature.id !== signatureId
            )

            return {
              signatures: newSignatures,
              currentSignature:
                state.currentSignature?.id === signatureId ? null : state.currentSignature,
              // 기본 서명이 삭제된 경우 첫 번째 서명을 기본으로 설정 (백엔드에서 처리)
              defaultSignature: deletedSignature?.isDefault
                ? newSignatures.length > 0
                  ? newSignatures.find((s) => s.isDefault) || null
                  : null
                : state.defaultSignature,
              isLoading: false,
            }
          })

          // 기본 서명 재로드
          get().loadDefaultSignature()
        } catch (error) {
          logError(error, '서명 삭제')
          const errorMessage = extractErrorMessage(error)
          set({ error: errorMessage, isLoading: false })
          throw new Error(errorMessage)
        }
      },

      // 기본 서명 설정
      setDefaultSignature: async (signatureId: string) => {
        try {
          set({ isLoading: true, error: null })
          await signatureApi.setDefaultSignature(signatureId)

          set((state) => {
            const updatedSignatures = state.signatures.map((signature) => ({
              ...signature,
              isDefault: signature.id === signatureId,
            }))

            const newDefaultSignature = updatedSignatures.find((s) => s.id === signatureId) || null

            return {
              signatures: updatedSignatures,
              defaultSignature: newDefaultSignature,
              isLoading: false,
            }
          })
        } catch (error) {
          logError(error, '기본 서명 설정')
          const errorMessage = extractErrorMessage(error)
          set({ error: errorMessage, isLoading: false })
          throw new Error(errorMessage)
        }
      },

      // 서명 복제
      duplicateSignature: async (signatureId: string) => {
        try {
          set({ isLoading: true, error: null })
          const duplicatedSignature = await signatureApi.duplicateSignature(signatureId)

          set((state) => ({
            signatures: [duplicatedSignature, ...state.signatures],
            isLoading: false,
          }))

          return duplicatedSignature
        } catch (error) {
          logError(error, '서명 복제')
          const errorMessage = extractErrorMessage(error)
          set({ error: errorMessage, isLoading: false })
          throw new Error(errorMessage)
        }
      },

      // 유틸리티
      clearError: () => set({ error: null }),

      getSignatureById: (signatureId: string) => {
        return get().signatures.find((signature) => signature.id === signatureId)
      },
    }),
    {
      name: 'signature-store',
    }
  )
)
