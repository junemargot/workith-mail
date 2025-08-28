import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import { useNavigate } from 'react-router-dom'
import { FileUpload } from '../components/FileUpload/FileUpload'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import type { MailSignature } from '../services/signatureApi'
import type { MailTemplate } from '../services/templateApi'
import { useAuthStore } from '../stores/authStore'
import { type SendMessageRequest, useMailStore } from '../stores/mailStore'
import { useSignatureStore } from '../stores/signatureStore'
import { useTemplateStore } from '../stores/templateStore'
import type { Attachment } from '../types/attachment'

export default function ComposePage() {
  const navigate = useNavigate()
  const user = useAuthStore((state) => state.user)
  const { sendMessage, saveDraft, isLoading } = useMailStore()

  // 템플릿 및 서명 스토어
  const { templates, loadTemplates, useTemplate: applyTemplate } = useTemplateStore()

  const { signatures, defaultSignature, loadSignatures, loadDefaultSignature } = useSignatureStore()

  const [formData, setFormData] = useState<SendMessageRequest>({
    toAddresses: [],
    ccAddresses: [],
    bccAddresses: [],
    subject: '',
    bodyText: '',
    bodyHtml: '',
    priority: 3,
    importance: 'NORMAL'
  })

  const [showCC, setShowCC] = useState(false)
  const [showBCC, setShowBCC] = useState(false)
  const [toInput, setToInput] = useState('')
  const [ccInput, setCcInput] = useState('')
  const [bccInput, setBccInput] = useState('')
  const [uploadedAttachments, setUploadedAttachments] = useState<Attachment[]>([])

  // 템플릿 및 서명 관련 상태
  const [showTemplateModal, setShowTemplateModal] = useState(false)
  const [showSignatureModal, setShowSignatureModal] = useState(false)
  const [selectedTemplate, setSelectedTemplate] = useState<MailTemplate | null>(null)
  const [selectedSignature, setSelectedSignature] = useState<MailSignature | null>(null)
  const [templateVariables, setTemplateVariables] = useState<Record<string, string>>({})
  const [showVariableModal, setShowVariableModal] = useState(false)
  const [signatureInserted, setSignatureInserted] = useState(false)
  const [removedSignature, setRemovedSignature] = useState(false)

  // 초기 로드 - user가 있을 때만 실행
  useEffect(() => {
    if (user) {
      loadTemplates()
      loadSignatures()
      loadDefaultSignature()
    }
  }, [user, loadTemplates, loadSignatures, loadDefaultSignature])

  // user 정보가 변경될 때 컴포넌트 상태 업데이트
  useEffect(() => {
    // user 정보가 없으면 로그인 페이지로 이동
    if (!user) {
      navigate('/login')
    }
  }, [user, navigate])

  // 기본 서명 자동 삽입
  useEffect(() => {
    if (
      defaultSignature?.content &&
      !signatureInserted &&
      !removedSignature &&
      formData.bodyText.trim() === '' &&
      defaultSignature.content.trim() !== ''
    ) {
      setFormData((prev) => ({
        ...prev,
        bodyText: `\n\n${defaultSignature.content}`
      }))
      setSelectedSignature(defaultSignature)
      setSignatureInserted(true)
    }
  }, [defaultSignature, signatureInserted, formData.bodyText, removedSignature])

  // 템플릿 적용 함수
  const handleApplyTemplate = async (template: MailTemplate) => {
    try {
      // 템플릿에서 변수 추출
      const variableMatches = template.variables ? JSON.parse(template.variables) : {}
      const variableKeys = Object.keys(variableMatches)

      if (variableKeys.length > 0) {
        // 변수가 있으면 변수 입력 모달 표시
        setSelectedTemplate(template)
        setTemplateVariables(variableKeys.reduce((acc, key) => ({ ...acc, [key]: '' }), {}))
        setShowVariableModal(true)
        setShowTemplateModal(false)
      } else {
        // 변수가 없으면 바로 적용
        const result = await applyTemplate({
          templateId: template.id,
          variableValues: {}
        })

        setFormData((prev) => ({
          ...prev,
          subject: result.subject || prev.subject,
          bodyText: result.content
        }))

        setShowTemplateModal(false)
        toast.success('템플릿이 적용되었습니다.')
      }
    } catch (_error) {
      toast.error('템플릿 적용에 실패했습니다.')
    }
  }

  // 변수 값과 함께 템플릿 적용
  const handleApplyTemplateWithVariables = async () => {
    if (!selectedTemplate) return

    try {
      const result = await applyTemplate({
        templateId: selectedTemplate.id,
        variableValues: templateVariables
      })

      setFormData((prev) => ({
        ...prev,
        subject: result.subject || prev.subject,
        bodyText: result.content
      }))

      setShowVariableModal(false)
      setSelectedTemplate(null)
      setTemplateVariables({})
      toast.success('템플릿이 적용되었습니다.')
    } catch (_error) {
      toast.error('템플릿 적용에 실패했습니다.')
    }
  }

  // 서명 적용 함수
  const handleApplySignature = (signature: MailSignature) => {
    // 기존 서명 제거
    let currentBody = formData.bodyText
    if (selectedSignature) {
      currentBody = currentBody.replace(selectedSignature.content, '').trim()
    }

    // 새 서명 추가
    setFormData((prev) => ({
      ...prev,
      bodyText: `${currentBody}\n\n${signature.content}`
    }))

    setSelectedSignature(signature)
    setShowSignatureModal(false)
    toast.success('서명이 적용되었습니다.')
  }

  // 서명 제거 함수
  const handleRemoveSignature = () => {
    if (selectedSignature?.content) {
      setFormData((prev) => ({
        ...prev,
        bodyText: prev.bodyText.replace(selectedSignature.content, '').trim()
      }))
      setSelectedSignature(null)
      setSignatureInserted(false)
      setRemovedSignature(true)
      toast.success('서명이 제거되었습니다.')
    }
  }

  const handleEmailInputKeyDown = (
    e: React.KeyboardEvent<HTMLInputElement>,
    type: 'to' | 'cc' | 'bcc'
  ) => {
    if (e.key === 'Enter' || e.key === ',') {
      e.preventDefault()
      const input = e.currentTarget.value.trim()
      if (input && isValidEmail(input)) {
        const fieldMap = {
          to: 'toAddresses',
          cc: 'ccAddresses',
          bcc: 'bccAddresses'
        } as const
        const field = fieldMap[type]
        setFormData((prev) => ({
          ...prev,
          [field]: [...(prev[field] || []), input]
        }))

        if (type === 'to') setToInput('')
        else if (type === 'cc') setCcInput('')
        else if (type === 'bcc') setBccInput('')
      } else if (input) {
        toast.error('유효한 이메일 주소를 입력해주세요.')
      }
    }
  }

  const isValidEmail = (email: string) => {
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
    return emailRegex.test(email)
  }

  const removeEmail = (email: string, type: 'to' | 'cc' | 'bcc') => {
    const fieldMap = {
      to: 'toAddresses',
      cc: 'ccAddresses',
      bcc: 'bccAddresses'
    } as const
    const field = fieldMap[type]
    setFormData((prev) => ({
      ...prev,
      [field]: prev[field]?.filter((e) => e !== email) || []
    }))
  }

  const handleSend = async () => {
    if (formData.toAddresses.length === 0) {
      toast.error('받는 사람을 입력해주세요.')
      return
    }

    if (!formData.subject.trim()) {
      toast.error('제목을 입력해주세요.')
      return
    }

    if (!formData.bodyText.trim()) {
      toast.error('내용을 입력해주세요.')
      return
    }

    try {
      // MinIO에 업로드된 첨부파일 ID들을 전달
      const messageWithAttachments = {
        ...formData,
        attachmentIds: uploadedAttachments.map((attachment) => attachment.id)
      }
      await sendMessage(messageWithAttachments)
      toast.success('메일이 발송되었습니다!')
      navigate('/mailbox/sent')
    } catch (_error) {
      toast.error('메일 발송에 실패했습니다.')
    }
  }

  const handleSaveDraft = async () => {
    try {
      // MinIO에 업로드된 첨부파일 ID들을 전달
      const messageWithAttachments = {
        ...formData,
        attachmentIds: uploadedAttachments.map((attachment) => attachment.id)
      }
      await saveDraft(messageWithAttachments)
      toast.success('임시저장되었습니다.')
    } catch (_error) {
      toast.error('임시저장에 실패했습니다.')
    }
  }

  // MinIO 파일 업로드 완료 시 호출되는 핸들러
  const handleUploadComplete = (attachments: Attachment[]) => {
    setUploadedAttachments((prev) => {
      // 기존 ID 목록
      const existingIds = new Set(prev.map((a) => a.id))
      // 중복되지 않은 새 첨부파일만 필터링
      const newAttachments = attachments.filter((a) => !existingIds.has(a.id))

      if (newAttachments.length > 0) {
        toast.success(`${newAttachments.length}개 파일이 업로드되었습니다.`)
      }

      return [...prev, ...newAttachments]
    })
  }

  const handleRemoveAttachment = (attachmentId: string) => {
    setUploadedAttachments(prev => prev.filter(att => att.id !== attachmentId))
    toast.success('첨부파일이 제거되었습니다.');
  }

  // 파일 업로드 에러 핸들러
  const handleUploadError = (error: string) => {
    console.error('파일 업로드 에러:', error)
  }

  const handleCancel = () => {
    if (window.confirm('작성 중인 메일이 저장되지 않습니다. 정말 나가시겠습니까?')) {
      navigate(-1)
    }
  }

  return (
    <div className="mx-auto max-w-4xl p-6">
      {/* Header */}
      <div className="mb-6 flex items-center justify-between">
        <h1 className="font-bold text-2xl text-gray-900">메일 작성</h1>
        <div className="flex items-center space-x-3">
          {/* 템플릿 버튼 */}
          <button
            type="button"
            onClick={() => setShowTemplateModal(true)}
            disabled={isLoading}
            className="rounded-md border border-purple-200 bg-purple-50 px-4 py-2 font-medium text-purple-700 text-sm hover:bg-purple-100 focus:outline-none focus:ring-2 focus:ring-purple-500 focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            템플릿
          </button>

          {/* 서명 버튼 */}
          <button
            type="button"
            onClick={() => setShowSignatureModal(true)}
            disabled={isLoading}
            className="rounded-md border border-green-200 bg-green-50 px-4 py-2 font-medium text-green-700 text-sm hover:bg-green-100 focus:outline-none focus:ring-2 focus:ring-green-500 focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            서명
          </button>

          <button
            type="button"
            onClick={handleSaveDraft}
            disabled={isLoading}
            className="rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            임시저장
          </button>
          <button
            type="button"
            onClick={handleCancel}
            disabled={isLoading}
            className="rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            취소
          </button>
          <button
            type="button"
            onClick={handleSend}
            disabled={isLoading}
            className="rounded-md border border-transparent bg-blue-600 px-6 py-2 font-medium text-sm text-white hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {isLoading ? <LoadingSpinner size="small" /> : '보내기'}
          </button>
        </div>
      </div>

      {/* Form */}
      <div className="rounded-lg bg-white shadow">
        <div className="p-6">
          {/* From */}
          <div className="mb-4">
            <div className="mb-2 block font-medium text-gray-700 text-sm">보낸사람</div>
            <div className="rounded-md bg-gray-50 p-3 text-gray-600 text-sm">
              {user?.name} &lt;{user?.email}&gt;
            </div>
          </div>

          {/* To */}
          <div className="mb-4">
            <div className="mb-2 block font-medium text-gray-700 text-sm">
              받는사람 <span className="text-red-500">*</span>
            </div>
            <div className="rounded-md border border-gray-300 p-2 focus-within:border-blue-500 focus-within:ring-2 focus-within:ring-blue-500">
              <div className="mb-2 flex flex-wrap gap-2">
                {formData.toAddresses.map((email, index) => (
                  <span
                    key={index}
                    className="inline-flex items-center rounded bg-blue-100 px-2 py-1 text-blue-800 text-sm"
                  >
                    {email}
                    <button
                      type="button"
                      onClick={() => removeEmail(email, 'to')}
                      className="ml-1 hover:text-blue-600"
                    >
                      ×
                    </button>
                  </span>
                ))}
              </div>
              <input
                type="email"
                value={toInput}
                onChange={(e) => setToInput(e.target.value)}
                onKeyDown={(e) => handleEmailInputKeyDown(e, 'to')}
                placeholder="이메일 주소를 입력하고 Enter를 누르세요"
                className="w-full border-none text-sm outline-none"
              />
            </div>
            <div className="mt-1 flex space-x-4">
              <button
                type="button"
                onClick={() => setShowCC(!showCC)}
                className="text-gray-600 text-sm hover:text-gray-900"
              >
                참조
              </button>
              <button
                type="button"
                onClick={() => setShowBCC(!showBCC)}
                className="text-gray-600 text-sm hover:text-gray-900"
              >
                숨은참조
              </button>
            </div>
          </div>

          {/* CC */}
          {showCC && (
            <div className="mb-4">
              <div className="mb-2 block font-medium text-gray-700 text-sm">참조</div>
              <div className="rounded-md border border-gray-300 p-2 focus-within:border-blue-500 focus-within:ring-2 focus-within:ring-blue-500">
                <div className="mb-2 flex flex-wrap gap-2">
                  {(formData.ccAddresses || []).map((email, index) => (
                    <span
                      key={index}
                      className="inline-flex items-center rounded bg-gray-100 px-2 py-1 text-gray-800 text-sm"
                    >
                      {email}
                      <button
                        type="button"
                        onClick={() => removeEmail(email, 'cc')}
                        className="ml-1 hover:text-gray-600"
                      >
                        ×
                      </button>
                    </span>
                  ))}
                </div>
                <input
                  type="email"
                  value={ccInput}
                  onChange={(e) => setCcInput(e.target.value)}
                  onKeyDown={(e) => handleEmailInputKeyDown(e, 'cc')}
                  placeholder="참조할 이메일 주소를 입력하세요"
                  className="w-full border-none text-sm outline-none"
                />
              </div>
            </div>
          )}

          {/* BCC */}
          {showBCC && (
            <div className="mb-4">
              <div className="mb-2 block font-medium text-gray-700 text-sm">숨은참조</div>
              <div className="rounded-md border border-gray-300 p-2 focus-within:border-blue-500 focus-within:ring-2 focus-within:ring-blue-500">
                <div className="mb-2 flex flex-wrap gap-2">
                  {(formData.bccAddresses || []).map((email, index) => (
                    <span
                      key={index}
                      className="inline-flex items-center rounded bg-gray-100 px-2 py-1 text-gray-800 text-sm"
                    >
                      {email}
                      <button
                        type="button"
                        onClick={() => removeEmail(email, 'bcc')}
                        className="ml-1 hover:text-gray-600"
                      >
                        ×
                      </button>
                    </span>
                  ))}
                </div>
                <input
                  type="email"
                  value={bccInput}
                  onChange={(e) => setBccInput(e.target.value)}
                  onKeyDown={(e) => handleEmailInputKeyDown(e, 'bcc')}
                  placeholder="숨은참조할 이메일 주소를 입력하세요"
                  className="w-full border-none text-sm outline-none"
                />
              </div>
            </div>
          )}

          {/* Subject */}
          <div className="mb-4">
            <div className="mb-2 block font-medium text-gray-700 text-sm">
              제목 <span className="text-red-500">*</span>
            </div>
            <input
              type="text"
              value={formData.subject}
              onChange={(e) => setFormData((prev) => ({ ...prev, subject: e.target.value }))}
              className="w-full rounded-md border border-gray-300 px-3 py-2 shadow-sm focus:border-blue-500 focus:ring-blue-500"
              placeholder="메일 제목을 입력하세요"
            />
          </div>

          {/* Priority */}
          <div className="mb-4">
            <div className="mb-2 block font-medium text-gray-700 text-sm">우선순위</div>
            <select
              value={formData.importance}
              onChange={(e) =>
                setFormData((prev) => ({
                  ...prev,
                  importance: e.target.value as 'LOW' | 'NORMAL' | 'HIGH'
                }))
              }
              className="rounded-md border border-gray-300 px-3 py-2 shadow-sm focus:border-blue-500 focus:ring-blue-500"
            >
              <option value="LOW">낮음</option>
              <option value="NORMAL">보통</option>
              <option value="HIGH">높음</option>
            </select>
          </div>

          {/* Body */}
          <div className="mb-6">
            <div className="mb-2 block font-medium text-gray-700 text-sm">
              내용 <span className="text-red-500">*</span>
            </div>
            <textarea
              value={formData.bodyText}
              onChange={(e) => setFormData((prev) => ({ ...prev, bodyText: e.target.value }))}
              rows={12}
              className="w-full rounded-md border border-gray-300 px-3 py-2 shadow-sm focus:border-blue-500 focus:ring-blue-500"
              placeholder="메일 내용을 입력하세요"
            />
          </div>

          {/* Attachments */}
          <div className="mb-4">
            <div className="mb-2 block font-medium text-gray-700 text-sm">첨부파일</div>
            <FileUpload
              onUploadComplete={handleUploadComplete}
              onUploadError={handleUploadError}
              disabled={isLoading}
              maxFileSize={25 * 1024 * 1024} // 25MB
              maxFiles={10}
              acceptedFileTypes={[
                'image/*',
                'application/pdf',
                'application/msword',
                'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
                'application/vnd.ms-excel',
                'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
                'text/plain',
                'application/zip',
                'application/x-rar-compressed'
              ]}
              
              // 새로운 props로 상태 동기화
              completedAttachments={uploadedAttachments}
              onRemoveAttachment={handleRemoveAttachment}
            />
          </div>

          {/* 업로드된 첨부파일 목록 표시 */}
          {uploadedAttachments.length > 0 && (
            <div className="mb-4">
              <div className="mb-2 block font-medium text-gray-700 text-sm">
                업로드된 첨부파일 ({uploadedAttachments.length}개)
              </div>
              <div className="space-y-2">
                {uploadedAttachments.map((attachment) => (
                  <div
                    key={attachment.id}
                    className="flex items-center justify-between rounded-lg border bg-gray-50 p-3"
                  >
                    <div className="flex items-center space-x-3">
                      <div className="flex-shrink-0">
                        <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-blue-100">
                          <span className="font-medium text-blue-600 text-xs">
                            {attachment.displayName?.split('.').pop()?.toUpperCase() || 'FILE'}
                          </span>
                        </div>
                      </div>
                      <div>
                        <p className="font-medium text-gray-900 text-sm">
                          {attachment.displayName || '파일'}
                        </p>
                        <p className="text-gray-500 text-xs">{attachment.formattedSize || ''}</p>
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        setUploadedAttachments((prev) => prev.filter((a) => a.id !== attachment.id))
                        toast.success('첨부파일이 제거되었습니다.')
                      }}
                      className="text-red-500 text-sm hover:text-red-700"
                    >
                      제거
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>

      {/* 템플릿 선택 모달 */}
      {showTemplateModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-600 bg-opacity-50">
          <div className="max-h-[80vh] w-2xl overflow-y-auto rounded-lg bg-white p-6 shadow-lg">
            <h3 className="mb-4 font-semibold text-lg">템플릿 선택</h3>

            {templates.length === 0 ? (
              <div className="py-8 text-center text-gray-500">등록된 템플릿이 없습니다.</div>
            ) : (
              <div className="max-h-96 space-y-3 overflow-y-auto">
                {templates.map((template) => (
                  <button
                    type="button"
                    key={template.id}
                    className="cursor-pointer rounded-lg border p-4 hover:bg-gray-50"
                    onClick={() => handleApplyTemplate(template)}
                  >
                    <div className="mb-2 flex items-start justify-between">
                      <h4 className="font-medium text-gray-900">{template.name}</h4>
                      <span className="text-gray-500 text-xs">사용: {template.usageCount}회</span>
                    </div>
                    {template.subject && (
                      <p className="mb-1 text-gray-600 text-sm">제목: {template.subject}</p>
                    )}
                    <p className="line-clamp-2 text-gray-500 text-sm">{template.content}</p>
                    {template.categoryName && (
                      <div className="mt-2 flex items-center">
                        <div
                          className="mr-1 h-2 w-2 rounded-full"
                          style={{ backgroundColor: template.categoryColor }}
                        ></div>
                        <span className="text-gray-500 text-xs">{template.categoryName}</span>
                      </div>
                    )}
                  </button>
                ))}
              </div>
            )}

            <div className="mt-6 flex justify-end">
              <button
                type="button"
                onClick={() => setShowTemplateModal(false)}
                className="rounded-md border border-gray-300 px-4 py-2 text-gray-600 hover:bg-gray-50"
              >
                취소
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 변수 입력 모달 */}
      {showVariableModal && selectedTemplate && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-600 bg-opacity-50">
          <div className="w-lg rounded-lg bg-white p-6 shadow-lg">
            <h3 className="mb-4 font-semibold text-lg">
              템플릿 변수 입력 - {selectedTemplate.name}
            </h3>

            <div className="mb-6 space-y-4">
              {Object.keys(templateVariables).map((variable) => (
                <div key={variable}>
                  <div className="mb-2 block font-medium text-gray-700 text-sm">{variable}</div>
                  <input
                    type="text"
                    value={templateVariables[variable]}
                    onChange={(e) =>
                      setTemplateVariables((prev) => ({
                        ...prev,
                        [variable]: e.target.value
                      }))
                    }
                    className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                    placeholder={`${variable} 값을 입력하세요`}
                  />
                </div>
              ))}
            </div>

            <div className="flex justify-end space-x-2">
              <button
                type="button"
                onClick={() => {
                  setShowVariableModal(false)
                  setSelectedTemplate(null)
                  setTemplateVariables({})
                }}
                className="rounded-md border border-gray-300 px-4 py-2 text-gray-600 hover:bg-gray-50"
              >
                취소
              </button>
              <button
                type="button"
                onClick={handleApplyTemplateWithVariables}
                className="rounded-md bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
              >
                적용
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 서명 선택 모달 */}
      {showSignatureModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-600 bg-opacity-50">
          <div className="max-h-[80vh] w-2xl overflow-y-auto rounded-lg bg-white p-6 shadow-lg">
            <h3 className="mb-4 font-semibold text-lg">서명 선택</h3>

            {/* 현재 선택된 서명 표시 */}
            {selectedSignature && formData.bodyText.includes(selectedSignature.content) && (
              <div className="mb-4 rounded-md border border-blue-200 bg-blue-50 p-3">
                <div className="flex items-center justify-between">
                  <span className="font-medium text-blue-800 text-sm">
                    현재 서명: {selectedSignature.name}
                  </span>
                  <button
                    type="button"
                    onClick={handleRemoveSignature}
                    className="text-red-600 text-sm hover:text-red-800"
                  >
                    제거
                  </button>
                </div>
              </div>
            )}

            {signatures.length === 0 ? (
              <div className="py-8 text-center text-gray-500">등록된 서명이 없습니다.</div>
            ) : (
              <div className="max-h-96 space-y-3 overflow-y-auto">
                {signatures.map((signature) => (
                  <button
                    type="button"
                    key={signature.id}
                    className={`w-full rounded-lg border border-gray-200 p-4 text-left transition-colors ${
                      selectedSignature?.id === signature.id
                        ? 'border-blue-300 bg-blue-50 shadow-sm'
                        : 'hover:border-gray-300 hover:bg-gray-50'
                    }`}
                    onClick={() => handleApplySignature(signature)}
                  >
                    <div className="mb-2 flex items-start justify-between">
                      <div className="flex items-center space-x-2">
                        <h4 className="font-medium text-gray-900">{signature.name}</h4>
                        {signature.isDefault && (
                          <span className="rounded-full bg-green-100 px-2 py-1 font-medium text-green-700 text-xs">
                            기본
                          </span>
                        )}
                        <span
                          className={`rounded-full px-2 py-1 font-medium text-xs ${
                            signature.signatureType === 'PERSONAL'
                              ? 'bg-blue-100 text-blue-700'
                              : 'bg-purple-100 text-purple-700'
                          }`}
                        >
                          {signature.signatureTypeDescription}
                        </span>
                      </div>
                    </div>

                    {/* 서명 미리보기 */}
                    <div className="max-h-20 overflow-y-auto rounded border bg-gray-50 p-2 text-sm">
                      <div className="whitespace-pre-wrap text-gray-700 leading-relaxed">
                        {signature.content}
                      </div>
                    </div>
                  </button>
                ))}
              </div>
            )}

            <div className="mt-6 flex justify-end">
              <button
                type="button"
                onClick={() => setShowSignatureModal(false)}
                className="rounded-md border border-gray-300 px-4 py-2 text-gray-600 hover:bg-gray-50"
              >
                취소
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
