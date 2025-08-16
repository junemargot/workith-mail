import type React from 'react'
import { useEffect, useState } from 'react'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import type { MailSignature } from '../services/signatureApi'
import { useSignatureStore } from '../stores/signatureStore'

const SignaturesPage: React.FC = () => {
  const {
    signatures,
    defaultSignature,
    isLoading,
    error,
    loadSignatures,
    loadDefaultSignature,
    createSignature,
    updateSignature,
    deleteSignature,
    setDefaultSignature,
    duplicateSignature,
    clearError,
  } = useSignatureStore()

  const [showSignatureModal, setShowSignatureModal] = useState(false)
  const [editingSignature, setEditingSignature] = useState<MailSignature | null>(null)
  const [filterType, setFilterType] = useState<'ALL' | 'PERSONAL' | 'BUSINESS'>('ALL')

  // 폼 상태
  const [signatureForm, setSignatureForm] = useState({
    name: '',
    content: '',
    signatureType: 'PERSONAL' as 'PERSONAL' | 'BUSINESS',
    includeImage: false,
    imageUrl: '',
  })

  useEffect(() => {
    loadSignatures()
    loadDefaultSignature()
  }, [])

  const handleCreateSignature = async (e: React.FormEvent) => {
    e.preventDefault()
    try {
      if (editingSignature) {
        await updateSignature(editingSignature.id, signatureForm)
      } else {
        await createSignature(signatureForm)
      }
      setShowSignatureModal(false)
      resetForm()
    } catch (error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const resetForm = () => {
    setSignatureForm({
      name: '',
      content: '',
      signatureType: 'PERSONAL',
      includeImage: false,
      imageUrl: '',
    })
    setEditingSignature(null)
  }

  const handleEditSignature = (signature: MailSignature) => {
    setEditingSignature(signature)
    setSignatureForm({
      name: signature.name,
      content: signature.content,
      signatureType: signature.signatureType,
      includeImage: signature.includeImage,
      imageUrl: signature.imageUrl || '',
    })
    setShowSignatureModal(true)
  }

  const handleDeleteSignature = async (signatureId: string) => {
    if (confirm('정말로 이 서명을 삭제하시겠습니까?')) {
      try {
        await deleteSignature(signatureId)
      } catch (error) {
        // 에러는 스토어에서 처리됨
      }
    }
  }

  const handleSetDefault = async (signatureId: string) => {
    try {
      await setDefaultSignature(signatureId)
    } catch (error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const handleDuplicate = async (signatureId: string) => {
    try {
      await duplicateSignature(signatureId)
    } catch (error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const filteredSignatures = signatures.filter((signature) => {
    if (filterType === 'ALL') return true
    return signature.signatureType === filterType
  })

  if (isLoading && signatures.length === 0) {
    return (
      <div className="flex justify-center items-center h-64">
        <LoadingSpinner />
      </div>
    )
  }

  return (
    <div className="p-6">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900 mb-4">메일 서명 관리</h1>

        {/* 에러 메시지 */}
        {error && (
          <div className="mb-4 p-4 bg-red-50 border border-red-200 rounded-md">
            <div className="flex">
              <div className="ml-3">
                <p className="text-sm text-red-700">{error}</p>
                <button
                  onClick={clearError}
                  className="text-sm text-red-600 underline hover:text-red-500"
                >
                  닫기
                </button>
              </div>
            </div>
          </div>
        )}

        {/* 기본 서명 표시 */}
        {defaultSignature && (
          <div className="mb-4 p-4 bg-blue-50 border border-blue-200 rounded-md">
            <h3 className="text-sm font-medium text-blue-800 mb-2">현재 기본 서명</h3>
            <div className="text-sm text-blue-700">{defaultSignature.name}</div>
          </div>
        )}

        {/* 액션 버튼들 */}
        <div className="flex justify-between items-center mb-6">
          <button
            onClick={() => setShowSignatureModal(true)}
            className="px-4 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700"
          >
            서명 추가
          </button>

          {/* 필터 */}
          <div className="flex space-x-2">
            <button
              onClick={() => setFilterType('ALL')}
              className={`px-3 py-1 rounded-md text-sm ${
                filterType === 'ALL'
                  ? 'bg-blue-100 text-blue-700'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              전체
            </button>
            <button
              onClick={() => setFilterType('PERSONAL')}
              className={`px-3 py-1 rounded-md text-sm ${
                filterType === 'PERSONAL'
                  ? 'bg-blue-100 text-blue-700'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              개인
            </button>
            <button
              onClick={() => setFilterType('BUSINESS')}
              className={`px-3 py-1 rounded-md text-sm ${
                filterType === 'BUSINESS'
                  ? 'bg-blue-100 text-blue-700'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              비즈니스
            </button>
          </div>
        </div>
      </div>

      {/* 서명 목록 */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {filteredSignatures.length === 0 ? (
          <div className="col-span-full text-center py-12 text-gray-500">
            등록된 서명이 없습니다.
          </div>
        ) : (
          filteredSignatures.map((signature) => (
            <div key={signature.id} className="bg-white p-6 rounded-lg shadow border">
              <div className="flex justify-between items-start mb-4">
                <div className="flex-1">
                  <div className="flex items-center space-x-2">
                    <h3 className="text-lg font-semibold text-gray-900">{signature.name}</h3>
                    {signature.isDefault && (
                      <span className="bg-green-100 text-green-700 px-2 py-1 rounded-full text-xs">
                        기본 서명
                      </span>
                    )}
                    <span
                      className={`px-2 py-1 rounded-full text-xs ${
                        signature.signatureType === 'PERSONAL'
                          ? 'bg-blue-100 text-blue-700'
                          : 'bg-purple-100 text-purple-700'
                      }`}
                    >
                      {signature.signatureTypeDescription}
                    </span>
                  </div>
                  <p className="text-sm text-gray-500 mt-1">
                    {new Date(signature.createdAt).toLocaleDateString()}
                  </p>
                </div>

                <div className="flex space-x-2">
                  {!signature.isDefault && (
                    <button
                      onClick={() => handleSetDefault(signature.id)}
                      className="text-green-600 hover:text-green-800 text-sm"
                      title="기본 서명으로 설정"
                    >
                      기본설정
                    </button>
                  )}
                  <button
                    onClick={() => handleEditSignature(signature)}
                    className="text-blue-600 hover:text-blue-800 text-sm"
                  >
                    수정
                  </button>
                  <button
                    onClick={() => handleDuplicate(signature.id)}
                    className="text-gray-600 hover:text-gray-800 text-sm"
                  >
                    복제
                  </button>
                  <button
                    onClick={() => handleDeleteSignature(signature.id)}
                    className="text-red-600 hover:text-red-800 text-sm"
                  >
                    삭제
                  </button>
                </div>
              </div>

              {/* 서명 미리보기 */}
              <div className="border rounded-md p-3 bg-gray-50 max-h-40 overflow-y-auto">
                <div className="text-sm" dangerouslySetInnerHTML={{ __html: signature.content }} />
              </div>

              {signature.includeImage && signature.imageUrl && (
                <div className="mt-2 text-xs text-gray-500">이미지 포함: {signature.imageUrl}</div>
              )}
            </div>
          ))
        )}
      </div>

      {/* 서명 추가/수정 모달 */}
      {showSignatureModal && (
        <div className="fixed inset-0 bg-gray-600 bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white p-6 rounded-lg shadow-lg w-2xl max-h-[90vh] overflow-y-auto">
            <h3 className="text-lg font-semibold mb-4">
              {editingSignature ? '서명 수정' : '서명 추가'}
            </h3>
            <form onSubmit={handleCreateSignature}>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">서명명</label>
                <input
                  type="text"
                  value={signatureForm.name}
                  onChange={(e) => setSignatureForm({ ...signatureForm, name: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                  required
                />
              </div>

              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">서명 타입</label>
                <select
                  value={signatureForm.signatureType}
                  onChange={(e) =>
                    setSignatureForm({
                      ...signatureForm,
                      signatureType: e.target.value as 'PERSONAL' | 'BUSINESS',
                    })
                  }
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                >
                  <option value="PERSONAL">개인</option>
                  <option value="BUSINESS">비즈니스</option>
                </select>
              </div>

              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">서명 내용</label>
                <textarea
                  value={signatureForm.content}
                  onChange={(e) => setSignatureForm({ ...signatureForm, content: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                  rows={8}
                  placeholder="홍길동&#10;마케팅팀 팀장&#10;Workith Company&#10;전화: 010-1234-5678&#10;이메일: hong@workith.com"
                  required
                />
                <p className="text-xs text-gray-500 mt-1">
                  HTML 태그를 사용하여 서명을 꾸밀 수 있습니다.
                </p>
              </div>

              <div className="mb-4">
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={signatureForm.includeImage}
                    onChange={(e) =>
                      setSignatureForm({ ...signatureForm, includeImage: e.target.checked })
                    }
                    className="mr-2"
                  />
                  <span className="text-sm text-gray-700">이미지 포함</span>
                </label>
              </div>

              {signatureForm.includeImage && (
                <div className="mb-4">
                  <label className="block text-sm font-medium text-gray-700 mb-2">이미지 URL</label>
                  <input
                    type="url"
                    value={signatureForm.imageUrl}
                    onChange={(e) =>
                      setSignatureForm({ ...signatureForm, imageUrl: e.target.value })
                    }
                    className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                    placeholder="https://example.com/logo.png"
                  />
                </div>
              )}

              {/* 미리보기 */}
              <div className="mb-6">
                <label className="block text-sm font-medium text-gray-700 mb-2">미리보기</label>
                <div className="border rounded-md p-3 bg-gray-50 min-h-20">
                  {signatureForm.content ? (
                    <div
                      className="text-sm"
                      dangerouslySetInnerHTML={{
                        __html: signatureForm.content.replace(/\\n/g, '<br>'),
                      }}
                    />
                  ) : (
                    <p className="text-gray-400 text-sm">
                      서명 내용을 입력하면 미리보기가 표시됩니다.
                    </p>
                  )}
                  {signatureForm.includeImage && signatureForm.imageUrl && (
                    <img
                      src={signatureForm.imageUrl}
                      alt="서명 이미지"
                      className="mt-2 max-w-40 max-h-20 object-contain"
                      onError={(e) => {
                        e.currentTarget.style.display = 'none'
                      }}
                    />
                  )}
                </div>
              </div>

              <div className="flex justify-end space-x-2">
                <button
                  type="button"
                  onClick={() => {
                    setShowSignatureModal(false)
                    resetForm()
                  }}
                  className="px-4 py-2 text-gray-600 border border-gray-300 rounded-md hover:bg-gray-50"
                >
                  취소
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700"
                  disabled={isLoading}
                >
                  {isLoading
                    ? editingSignature
                      ? '수정 중...'
                      : '추가 중...'
                    : editingSignature
                      ? '수정'
                      : '추가'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}

export default SignaturesPage
