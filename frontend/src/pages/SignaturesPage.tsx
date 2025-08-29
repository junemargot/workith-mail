import type React from 'react'
import { useEffect, useState } from 'react'
import { useSignaturesTranslation, useCommonTranslation } from '../hooks/useTranslation'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import type { MailSignature } from '../services/signatureApi'
import { useSignatureStore } from '../stores/signatureStore'

// 아이콘 컴포넌트
const ImageIcon = () => (
  <svg className="h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z" />
  </svg>
)

const SignaturesPage: React.FC = () => {
  const { t: tSignatures } = useSignaturesTranslation()
  const { t: tCommon } = useCommonTranslation()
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
  }, [loadDefaultSignature, loadSignatures])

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
    } catch (_error) {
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
    if (confirm(tSignatures('confirmDelete'))) {
      try {
        await deleteSignature(signatureId)
      } catch (_error) {
        // 에러는 스토어에서 처리됨
      }
    }
  }

  const handleSetDefault = async (signatureId: string) => {
    try {
      await setDefaultSignature(signatureId)
    } catch (_error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const handleDuplicate = async (signatureId: string) => {
    try {
      await duplicateSignature(signatureId)
    } catch (_error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const filteredSignatures = signatures.filter((signature) => {
    if (filterType === 'ALL') return true
    return signature.signatureType === filterType
  })

  if (isLoading && signatures.length === 0) {
    return (
      <div className="flex h-64 items-center justify-center">
        <LoadingSpinner />
      </div>
    )
  }

  return (
    <div className="p-6">
      <div className="mb-6">
                 <h1 className="mb-4 font-bold text-2xl text-gray-900">{tSignatures('title')}</h1>

        {/* 에러 메시지 */}
        {error && (
          <div className="mb-4 rounded-md border border-red-200 bg-red-50 p-4">
            <div className="flex">
              <div className="ml-3">
                <p className="text-red-700 text-sm">{error}</p>
                <button
                  type="button"
                  onClick={clearError}
                  className="text-red-600 text-sm underline hover:text-red-500"
                >
                                     {tSignatures('close')}
                </button>
              </div>
            </div>
          </div>
        )}

        {/* 기본 서명 표시 */}
        {defaultSignature && (
          <div className="mb-4 rounded-md border border-blue-200 bg-blue-50 p-4">
                         <h3 className="mb-2 font-medium text-blue-800 text-sm">{tSignatures('currentDefault')}</h3>
            <div className="text-blue-700 text-sm">{defaultSignature.name}</div>
          </div>
        )}

        {/* 액션 버튼들 */}
        <div className="mb-6 flex items-center justify-between">
          <button
            type="button"
            onClick={() => setShowSignatureModal(true)}
            className="rounded-md bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
          >
            {tSignatures('createSignature')}
          </button>

          {/* 필터 */}
          <div className="flex space-x-2">
            <button
              type="button"
              onClick={() => setFilterType('ALL')}
              className={`rounded-md px-3 py-1 text-sm ${
                filterType === 'ALL'
                  ? 'bg-blue-100 text-blue-700'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              {tSignatures('types.all')}
            </button>
            <button
              type="button"
              onClick={() => setFilterType('PERSONAL')}
              className={`rounded-md px-3 py-1 text-sm ${
                filterType === 'PERSONAL'
                  ? 'bg-blue-100 text-blue-700'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              {tSignatures('types.personal')}
            </button>
            <button
              onClick={() => setFilterType('BUSINESS')}
              className={`rounded-md px-3 py-1 text-sm ${
                filterType === 'BUSINESS'
                  ? 'bg-blue-100 text-blue-700'
                  : 'text-gray-600 hover:bg-gray-100'
              }`}
            >
              {tSignatures('types.business')}
            </button>
          </div>
        </div>
      </div>

      {/* 서명 목록 */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        {filteredSignatures.length === 0 ? (
          <div className="col-span-full py-12 text-center text-gray-500">
            {tSignatures('noSignatures')}
          </div>
        ) : (
          filteredSignatures.map((signature) => (
            <div key={signature.id} className="rounded-lg border bg-white p-6 shadow">
              <div className="mb-4 flex items-start justify-between">
                <div className="flex-1">
                  <div className="flex items-center space-x-2">
                    <h3 className="font-semibold text-gray-900 text-lg">{signature.name}</h3>
                    {signature.isDefault && (
                      <span className="rounded-full bg-green-100 px-2 py-1 text-green-700 text-xs">
                        {tSignatures('defaultSignature')}
                      </span>
                    )}
                    <span
                      className={`rounded-full px-2 py-1 text-xs ${
                        signature.signatureType === 'PERSONAL'
                          ? 'bg-blue-100 text-blue-700'
                          : 'bg-purple-100 text-purple-700'
                      }`}
                    >
                      {signature.signatureTypeDescription}
                    </span>
                  </div>
                  <p className="mt-1 text-gray-500 text-sm">
                    {new Date(signature.createdAt).toLocaleDateString()}
                  </p>
                </div>

                <div className="flex space-x-2">
                  {!signature.isDefault && (
                    <button
                      onClick={() => handleSetDefault(signature.id)}
                      className="text-green-600 text-sm hover:text-green-800"
                      title={tSignatures('setDefault')}
                    >
                      {tSignatures('setDefault')}
                    </button>
                  )}
                  <button
                    onClick={() => handleEditSignature(signature)}
                    className="text-blue-600 text-sm hover:text-blue-800"
                  >
                    {tCommon('edit')}
                  </button>
                  <button
                    onClick={() => handleDuplicate(signature.id)}
                    className="text-gray-600 text-sm hover:text-gray-800"
                  >
                                         {tSignatures('duplicate')}
                   </button>
                   <button
                     onClick={() => handleDeleteSignature(signature.id)}
                     className="text-red-600 text-sm hover:text-red-800"
                   >
                     {tCommon('delete')}
                  </button>
                </div>
              </div>

              {/* 서명 미리보기 */}
              <div className="max-h-40 overflow-y-auto rounded-md border bg-gray-50 p-3">
                <div className="text-sm" dangerouslySetInnerHTML={{ __html: signature.content }} />
              </div>

                             {signature.includeImage && signature.imageUrl && (
                 <div className="mt-3 flex items-center space-x-2 rounded-md bg-blue-50 p-2">
                   <ImageIcon />
                   <span className="text-xs font-medium text-blue-700">{tSignatures('imageIncluded')}</span>
                   <a 
                     href={signature.imageUrl}
                     target="_blank"
                     rel="noopener noreferrer"
                     className="ml-auto text-blue-600 hover:text-blue-800 transition-colors"
                     title={tSignatures('viewImage')}
                   >
                     <svg className="h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                       <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M10 6H6a2 2 0 00-2 2v10a2 2 0 002 2h10a2 2 0 002-2v-4M14 4h6m0 0v6m0-6L10 14" />
                     </svg>
                   </a>
                 </div>
               )}
            </div>
          ))
        )}
      </div>

      {/* 서명 추가/수정 모달 */}
      {showSignatureModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-600 bg-opacity-50">
          <div className="max-h-[90vh] w-2xl overflow-y-auto rounded-lg bg-white p-6 shadow-lg">
                         <h3 className="mb-4 font-semibold text-lg">
               {editingSignature ? tSignatures('editSignature') : tSignatures('createSignature')}
             </h3>
            <form onSubmit={handleCreateSignature}>
              <div className="mb-4">
                <label
                  htmlFor="signature-name"
                  className="mb-2 block font-medium text-gray-700 text-sm"
                >
                                     {tSignatures('form.name')}
                </label>
                <input
                  id="signature-name"
                  type="text"
                  value={signatureForm.name}
                  onChange={(e) => setSignatureForm({ ...signatureForm, name: e.target.value })}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  required
                />
              </div>

              <div className="mb-4">
                <label
                  htmlFor="signature-type"
                  className="mb-2 block font-medium text-gray-700 text-sm"
                >
                                     {tSignatures('form.type')}
                </label>
                <select
                  id="signature-type"
                  value={signatureForm.signatureType}
                  onChange={(e) =>
                    setSignatureForm({
                      ...signatureForm,
                      signatureType: e.target.value as 'PERSONAL' | 'BUSINESS',
                    })
                  }
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                >
                                     <option value="PERSONAL">{tSignatures('types.personal')}</option>
                   <option value="BUSINESS">{tSignatures('types.business')}</option>
                </select>
              </div>

              <div className="mb-4">
                <label
                  htmlFor="signature-content"
                  className="mb-2 block font-medium text-gray-700 text-sm"
                >
                  {tSignatures('form.content')}
                </label>
                <textarea
                  id="signature-content"
                  value={signatureForm.content}
                  onChange={(e) => setSignatureForm({ ...signatureForm, content: e.target.value })}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  rows={8}
                  placeholder="홍길동&#10;마케팅팀 팀장&#10;Workith Company&#10;전화: 010-1234-5678&#10;이메일: hong@workith.com"
                  required
                />
                <p className="mt-1 text-gray-500 text-xs">
                  {tSignatures('form.htmlUsage')}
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
                                     <span className="text-gray-700 text-sm">{tSignatures('form.includeImage')}</span>
                </label>
              </div>

              {signatureForm.includeImage && (
                <div className="mb-4">
                  <label
                    htmlFor="signature-image-url"
                    className="mb-2 block font-medium text-gray-700 text-sm"
                  >
                                         {tSignatures('form.imageUrl')}
                  </label>
                  <input
                    id="signature-image-url"
                    type="url"
                    value={signatureForm.imageUrl}
                    onChange={(e) =>
                      setSignatureForm({ ...signatureForm, imageUrl: e.target.value })
                    }
                    className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                    placeholder="https://example.com/logo.png"
                  />
                </div>
              )}

              {/* 미리보기 */}
              <div className="mb-6">
                                 <span className="mb-2 block font-medium text-gray-700 text-sm">{tSignatures('preview')}</span>
                <div className="min-h-20 rounded-md border bg-gray-50 p-3">
                  {signatureForm.content ? (
                    <div
                      className="text-sm"
                      dangerouslySetInnerHTML={{
                        __html: signatureForm.content.replace(/\\n/g, '<br>'),
                      }}
                    />
                  ) : (
                                         <p className="text-gray-400 text-sm">
                       {tSignatures('previewDescription')}
                     </p>
                  )}
                  {signatureForm.includeImage && signatureForm.imageUrl && (
                                         <img
                       src={signatureForm.imageUrl}
                       alt={tSignatures('signatureImage')}
                      className="mt-2 max-h-20 max-w-40 object-contain"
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
                  className="rounded-md border border-gray-300 px-4 py-2 text-gray-600 hover:bg-gray-50"
                >
                                     {tCommon('cancel')}
                 </button>
                 <button
                   type="submit"
                   className="rounded-md bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
                   disabled={isLoading}
                 >
                   {isLoading
                     ? editingSignature
                       ? tSignatures('editing')
                       : tSignatures('adding')
                     : editingSignature
                       ? tSignatures('edit')
                       : tSignatures('add')}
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
