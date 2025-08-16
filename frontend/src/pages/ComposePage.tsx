import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { useMailStore, type SendMessageRequest } from '../stores/mailStore'
import { useAuthStore } from '../stores/authStore'
import { useTemplateStore } from '../stores/templateStore'
import { useSignatureStore } from '../stores/signatureStore'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import { FileUpload } from '../components/FileUpload/FileUpload'
import type { Attachment } from '../types/attachment'
import { MailTemplate } from '../services/templateApi'
import { MailSignature } from '../services/signatureApi'
import toast from 'react-hot-toast'

export default function ComposePage() {
  const navigate = useNavigate()
  const user = useAuthStore((state) => state.user)
  const { sendMessage, saveDraft, isLoading } = useMailStore()
  
  // 템플릿 및 서명 스토어
  const { 
    templates, 
    signatures: templateSignatures,
    loadTemplates, 
    useTemplate 
  } = useTemplateStore()
  
  const { 
    signatures, 
    defaultSignature, 
    loadSignatures, 
    loadDefaultSignature 
  } = useSignatureStore()
  
  const [formData, setFormData] = useState<SendMessageRequest>({
    to: [],
    cc: [],
    bcc: [],
    subject: '',
    body: '',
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
    if (defaultSignature && !formData.body.includes(defaultSignature.content)) {
      setFormData(prev => ({
        ...prev,
        body: prev.body + '\n\n' + defaultSignature.content
      }))
      setSelectedSignature(defaultSignature)
    }
  }, [defaultSignature])
  
  // 템플릿 적용 함수
  const handleApplyTemplate = async (template: MailTemplate) => {
    try {
      // 템플릿에서 변수 추출
      const variableMatches = template.variables ? JSON.parse(template.variables) : {}
      const variableKeys = Object.keys(variableMatches)
      
      if (variableKeys.length > 0) {
        // 변수가 있으면 변수 입력 모달 표시
        setSelectedTemplate(template)
        setTemplateVariables(
          variableKeys.reduce((acc, key) => ({ ...acc, [key]: '' }), {})
        )
        setShowVariableModal(true)
        setShowTemplateModal(false)
      } else {
        // 변수가 없으면 바로 적용
        const result = await useTemplate({
          templateId: template.id,
          variableValues: {}
        })
        
        setFormData(prev => ({
          ...prev,
          subject: result.subject || prev.subject,
          body: result.content
        }))
        
        setShowTemplateModal(false)
        toast.success('템플릿이 적용되었습니다.')
      }
    } catch (error) {
      toast.error('템플릿 적용에 실패했습니다.')
    }
  }
  
  // 변수 값과 함께 템플릿 적용
  const handleApplyTemplateWithVariables = async () => {
    if (!selectedTemplate) return
    
    try {
      const result = await useTemplate({
        templateId: selectedTemplate.id,
        variableValues: templateVariables
      })
      
      setFormData(prev => ({
        ...prev,
        subject: result.subject || prev.subject,
        body: result.content
      }))
      
      setShowVariableModal(false)
      setSelectedTemplate(null)
      setTemplateVariables({})
      toast.success('템플릿이 적용되었습니다.')
    } catch (error) {
      toast.error('템플릿 적용에 실패했습니다.')
    }
  }
  
  // 서명 적용 함수
  const handleApplySignature = (signature: MailSignature) => {
    // 기존 서명 제거
    let currentBody = formData.body
    if (selectedSignature) {
      currentBody = currentBody.replace(selectedSignature.content, '').trim()
    }
    
    // 새 서명 추가
    setFormData(prev => ({
      ...prev,
      body: currentBody + '\n\n' + signature.content
    }))
    
    setSelectedSignature(signature)
    setShowSignatureModal(false)
    toast.success('서명이 적용되었습니다.')
  }
  
  // 서명 제거 함수
  const handleRemoveSignature = () => {
    if (selectedSignature) {
      setFormData(prev => ({
        ...prev,
        body: prev.body.replace(selectedSignature.content, '').trim()
      }))
      setSelectedSignature(null)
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
        setFormData(prev => ({
          ...prev,
          [type]: [...prev[type]!, input]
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
    setFormData(prev => ({
      ...prev,
      [type]: prev[type]!.filter(e => e !== email)
    }))
  }
  
  const handleSend = async () => {
    if (formData.to.length === 0) {
      toast.error('받는 사람을 입력해주세요.')
      return
    }
    
    if (!formData.subject.trim()) {
      toast.error('제목을 입력해주세요.')
      return
    }
    
    if (!formData.body.trim()) {
      toast.error('내용을 입력해주세요.')
      return
    }
    
    try {
      // MinIO에 업로드된 첨부파일 ID들을 전달
      const messageWithAttachments = {
        ...formData,
        attachmentIds: uploadedAttachments.map(attachment => attachment.id)
      }
      await sendMessage(messageWithAttachments)
      toast.success('메일이 발송되었습니다!')
      navigate('/mailbox/sent')
    } catch (error) {
      toast.error('메일 발송에 실패했습니다.')
    }
  }
  
  const handleSaveDraft = async () => {
    try {
      // MinIO에 업로드된 첨부파일 ID들을 전달
      const messageWithAttachments = {
        ...formData,
        attachmentIds: uploadedAttachments.map(attachment => attachment.id)
      }
      await saveDraft(messageWithAttachments)
      toast.success('임시저장되었습니다.')
    } catch (error) {
      toast.error('임시저장에 실패했습니다.')
    }
  }

  // MinIO 파일 업로드 완료 시 호출되는 핸들러
  const handleUploadComplete = (attachments: Attachment[]) => {
    setUploadedAttachments(prev => {
      // 기존 ID 목록
      const existingIds = new Set(prev.map(a => a.id))
      // 중복되지 않은 새 첨부파일만 필터링
      const newAttachments = attachments.filter(a => !existingIds.has(a.id))
      
      if (newAttachments.length > 0) {
        toast.success(`${newAttachments.length}개 파일이 업로드되었습니다.`)
      }
      
      return [...prev, ...newAttachments]
    })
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
    <div className="max-w-4xl mx-auto p-6">
      {/* Header */}
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-gray-900">메일 작성</h1>
        <div className="flex items-center space-x-3">
          {/* 템플릿 버튼 */}
          <button
            onClick={() => setShowTemplateModal(true)}
            disabled={isLoading}
            className="px-4 py-2 text-sm font-medium text-purple-700 bg-purple-50 border border-purple-200 rounded-md hover:bg-purple-100 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-purple-500 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            템플릿
          </button>
          
          {/* 서명 버튼 */}
          <button
            onClick={() => setShowSignatureModal(true)}
            disabled={isLoading}
            className="px-4 py-2 text-sm font-medium text-green-700 bg-green-50 border border-green-200 rounded-md hover:bg-green-100 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-green-500 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            서명
          </button>
          
          <button
            onClick={handleSaveDraft}
            disabled={isLoading}
            className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-blue-500 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            임시저장
          </button>
          <button
            onClick={handleCancel}
            disabled={isLoading}
            className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-blue-500 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            취소
          </button>
          <button
            onClick={handleSend}
            disabled={isLoading}
            className="px-6 py-2 text-sm font-medium text-white bg-blue-600 border border-transparent rounded-md hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-blue-500 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {isLoading ? <LoadingSpinner size="small" /> : '보내기'}
          </button>
        </div>
      </div>
      
      {/* Form */}
      <div className="bg-white shadow rounded-lg">
        <div className="p-6">
          {/* From */}
          <div className="mb-4">
            <label className="block text-sm font-medium text-gray-700 mb-2">
              보낸사람
            </label>
            <div className="text-sm text-gray-600 bg-gray-50 p-3 rounded-md">
              {user?.name} &lt;{user?.email}&gt;
            </div>
          </div>
          
          {/* To */}
          <div className="mb-4">
            <label className="block text-sm font-medium text-gray-700 mb-2">
              받는사람 <span className="text-red-500">*</span>
            </label>
            <div className="border border-gray-300 rounded-md p-2 focus-within:ring-2 focus-within:ring-blue-500 focus-within:border-blue-500">
              <div className="flex flex-wrap gap-2 mb-2">
                {formData.to.map((email, index) => (
                  <span
                    key={index}
                    className="inline-flex items-center px-2 py-1 text-sm bg-blue-100 text-blue-800 rounded"
                  >
                    {email}
                    <button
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
                className="w-full border-none outline-none text-sm"
              />
            </div>
            <div className="mt-1 flex space-x-4">
              <button
                onClick={() => setShowCC(!showCC)}
                className="text-sm text-gray-600 hover:text-gray-900"
              >
                참조
              </button>
              <button
                onClick={() => setShowBCC(!showBCC)}
                className="text-sm text-gray-600 hover:text-gray-900"
              >
                숨은참조
              </button>
            </div>
          </div>
          
          {/* CC */}
          {showCC && (
            <div className="mb-4">
              <label className="block text-sm font-medium text-gray-700 mb-2">
                참조
              </label>
              <div className="border border-gray-300 rounded-md p-2 focus-within:ring-2 focus-within:ring-blue-500 focus-within:border-blue-500">
                <div className="flex flex-wrap gap-2 mb-2">
                  {formData.cc?.map((email, index) => (
                    <span
                      key={index}
                      className="inline-flex items-center px-2 py-1 text-sm bg-gray-100 text-gray-800 rounded"
                    >
                      {email}
                      <button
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
                  className="w-full border-none outline-none text-sm"
                />
              </div>
            </div>
          )}
          
          {/* BCC */}
          {showBCC && (
            <div className="mb-4">
              <label className="block text-sm font-medium text-gray-700 mb-2">
                숨은참조
              </label>
              <div className="border border-gray-300 rounded-md p-2 focus-within:ring-2 focus-within:ring-blue-500 focus-within:border-blue-500">
                <div className="flex flex-wrap gap-2 mb-2">
                  {formData.bcc?.map((email, index) => (
                    <span
                      key={index}
                      className="inline-flex items-center px-2 py-1 text-sm bg-gray-100 text-gray-800 rounded"
                    >
                      {email}
                      <button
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
                  className="w-full border-none outline-none text-sm"
                />
              </div>
            </div>
          )}
          
          {/* Subject */}
          <div className="mb-4">
            <label className="block text-sm font-medium text-gray-700 mb-2">
              제목 <span className="text-red-500">*</span>
            </label>
            <input
              type="text"
              value={formData.subject}
              onChange={(e) => setFormData(prev => ({ ...prev, subject: e.target.value }))}
              className="w-full px-3 py-2 border border-gray-300 rounded-md shadow-sm focus:ring-blue-500 focus:border-blue-500"
              placeholder="메일 제목을 입력하세요"
            />
          </div>
          
          {/* Priority */}
          <div className="mb-4">
            <label className="block text-sm font-medium text-gray-700 mb-2">
              우선순위
            </label>
            <select
              value={formData.importance}
              onChange={(e) => setFormData(prev => ({ ...prev, importance: e.target.value as 'LOW' | 'NORMAL' | 'HIGH' }))}
              className="px-3 py-2 border border-gray-300 rounded-md shadow-sm focus:ring-blue-500 focus:border-blue-500"
            >
              <option value="LOW">낮음</option>
              <option value="NORMAL">보통</option>
              <option value="HIGH">높음</option>
            </select>
          </div>
          
          {/* Body */}
          <div className="mb-6">
            <label className="block text-sm font-medium text-gray-700 mb-2">
              내용 <span className="text-red-500">*</span>
            </label>
            <textarea
              value={formData.body}
              onChange={(e) => setFormData(prev => ({ ...prev, body: e.target.value }))}
              rows={12}
              className="w-full px-3 py-2 border border-gray-300 rounded-md shadow-sm focus:ring-blue-500 focus:border-blue-500"
              placeholder="메일 내용을 입력하세요"
            />
          </div>
          
          {/* Attachments */}
          <div className="mb-4">
            <label className="block text-sm font-medium text-gray-700 mb-2">
              첨부파일
            </label>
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
            />
          </div>

          {/* 업로드된 첨부파일 목록 표시 */}
          {uploadedAttachments.length > 0 && (
            <div className="mb-4">
              <label className="block text-sm font-medium text-gray-700 mb-2">
                업로드된 첨부파일 ({uploadedAttachments.length}개)
              </label>
              <div className="space-y-2">
                {uploadedAttachments.map((attachment) => (
                  <div
                    key={attachment.id}
                    className="flex items-center justify-between p-3 bg-gray-50 rounded-lg border"
                  >
                    <div className="flex items-center space-x-3">
                      <div className="flex-shrink-0">
                        <div className="w-8 h-8 bg-blue-100 rounded-lg flex items-center justify-center">
                          <span className="text-xs font-medium text-blue-600">
                            {attachment.displayName?.split('.').pop()?.toUpperCase() || 'FILE'}
                          </span>
                        </div>
                      </div>
                      <div>
                        <p className="text-sm font-medium text-gray-900">
                          {attachment.displayName || '파일'}
                        </p>
                        <p className="text-xs text-gray-500">
                          {attachment.formattedSize || ''}
                        </p>
                      </div>
                    </div>
                    <button
                      onClick={() => {
                        setUploadedAttachments(prev => 
                          prev.filter(a => a.id !== attachment.id)
                        )
                        toast.success('첨부파일이 제거되었습니다.')
                      }}
                      className="text-red-500 hover:text-red-700 text-sm"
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
        <div className="fixed inset-0 bg-gray-600 bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white p-6 rounded-lg shadow-lg w-2xl max-h-[80vh] overflow-y-auto">
            <h3 className="text-lg font-semibold mb-4">템플릿 선택</h3>
            
            {templates.length === 0 ? (
              <div className="text-center py-8 text-gray-500">
                등록된 템플릿이 없습니다.
              </div>
            ) : (
              <div className="space-y-3 max-h-96 overflow-y-auto">
                {templates.map((template) => (
                  <div
                    key={template.id}
                    className="border rounded-lg p-4 hover:bg-gray-50 cursor-pointer"
                    onClick={() => handleApplyTemplate(template)}
                  >
                    <div className="flex justify-between items-start mb-2">
                      <h4 className="font-medium text-gray-900">{template.name}</h4>
                      <span className="text-xs text-gray-500">
                        사용: {template.usageCount}회
                      </span>
                    </div>
                    {template.subject && (
                      <p className="text-sm text-gray-600 mb-1">
                        제목: {template.subject}
                      </p>
                    )}
                    <p className="text-sm text-gray-500 line-clamp-2">
                      {template.content}
                    </p>
                    {template.categoryName && (
                      <div className="flex items-center mt-2">
                        <div
                          className="w-2 h-2 rounded-full mr-1"
                          style={{ backgroundColor: template.categoryColor }}
                        ></div>
                        <span className="text-xs text-gray-500">
                          {template.categoryName}
                        </span>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}
            
            <div className="flex justify-end mt-6">
              <button
                onClick={() => setShowTemplateModal(false)}
                className="px-4 py-2 text-gray-600 border border-gray-300 rounded-md hover:bg-gray-50"
              >
                취소
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 변수 입력 모달 */}
      {showVariableModal && selectedTemplate && (
        <div className="fixed inset-0 bg-gray-600 bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white p-6 rounded-lg shadow-lg w-lg">
            <h3 className="text-lg font-semibold mb-4">
              템플릿 변수 입력 - {selectedTemplate.name}
            </h3>
            
            <div className="space-y-4 mb-6">
              {Object.keys(templateVariables).map((variable) => (
                <div key={variable}>
                  <label className="block text-sm font-medium text-gray-700 mb-2">
                    {variable}
                  </label>
                  <input
                    type="text"
                    value={templateVariables[variable]}
                    onChange={(e) => setTemplateVariables(prev => ({
                      ...prev,
                      [variable]: e.target.value
                    }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                    placeholder={`${variable} 값을 입력하세요`}
                  />
                </div>
              ))}
            </div>
            
            <div className="flex justify-end space-x-2">
              <button
                onClick={() => {
                  setShowVariableModal(false)
                  setSelectedTemplate(null)
                  setTemplateVariables({})
                }}
                className="px-4 py-2 text-gray-600 border border-gray-300 rounded-md hover:bg-gray-50"
              >
                취소
              </button>
              <button
                onClick={handleApplyTemplateWithVariables}
                className="px-4 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700"
              >
                적용
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 서명 선택 모달 */}
      {showSignatureModal && (
        <div className="fixed inset-0 bg-gray-600 bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white p-6 rounded-lg shadow-lg w-2xl max-h-[80vh] overflow-y-auto">
            <h3 className="text-lg font-semibold mb-4">서명 선택</h3>
            
            {/* 현재 선택된 서명 표시 */}
            {selectedSignature && (
              <div className="mb-4 p-3 bg-blue-50 border border-blue-200 rounded-md">
                <div className="flex justify-between items-center">
                  <span className="text-sm font-medium text-blue-800">
                    현재 서명: {selectedSignature.name}
                  </span>
                  <button
                    onClick={handleRemoveSignature}
                    className="text-sm text-red-600 hover:text-red-800"
                  >
                    제거
                  </button>
                </div>
              </div>
            )}
            
            {signatures.length === 0 ? (
              <div className="text-center py-8 text-gray-500">
                등록된 서명이 없습니다.
              </div>
            ) : (
              <div className="space-y-3 max-h-96 overflow-y-auto">
                {signatures.map((signature) => (
                  <div
                    key={signature.id}
                    className={`border rounded-lg p-4 cursor-pointer ${
                      selectedSignature?.id === signature.id
                        ? 'bg-blue-50 border-blue-200'
                        : 'hover:bg-gray-50'
                    }`}
                    onClick={() => handleApplySignature(signature)}
                  >
                    <div className="flex justify-between items-start mb-2">
                      <div className="flex items-center space-x-2">
                        <h4 className="font-medium text-gray-900">{signature.name}</h4>
                        {signature.isDefault && (
                          <span className="bg-green-100 text-green-700 px-2 py-1 rounded-full text-xs">
                            기본
                          </span>
                        )}
                        <span className={`px-2 py-1 rounded-full text-xs ${
                          signature.signatureType === 'PERSONAL'
                            ? 'bg-blue-100 text-blue-700'
                            : 'bg-purple-100 text-purple-700'
                        }`}>
                          {signature.signatureTypeDescription}
                        </span>
                      </div>
                    </div>
                    
                    {/* 서명 미리보기 */}
                    <div className="border rounded p-2 bg-gray-50 text-sm max-h-20 overflow-y-auto">
                      <div dangerouslySetInnerHTML={{ __html: signature.content.replace(/\n/g, '<br>') }} />
                    </div>
                  </div>
                ))}
              </div>
            )}
            
            <div className="flex justify-end mt-6">
              <button
                onClick={() => setShowSignatureModal(false)}
                className="px-4 py-2 text-gray-600 border border-gray-300 rounded-md hover:bg-gray-50"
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