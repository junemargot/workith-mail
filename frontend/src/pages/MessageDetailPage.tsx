import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import { useNavigate, useParams } from 'react-router-dom'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import { typedApi } from '../services/typedApiClient'
import { useMailStore } from '../stores/mailStore'

export default function MessageDetailPage() {
  const { messageId } = useParams<{ messageId: string }>()
  const navigate = useNavigate()
  const { selectedMessage, selectMessage, toggleStar, deleteMessage, markAsUnread, isLoading } =
    useMailStore()
  const [showReplyForm, setShowReplyForm] = useState(false)
  const [showForwardForm, setShowForwardForm] = useState(false)
  const [replyType, setReplyType] = useState<'reply' | 'reply-all'>('reply')

  useEffect(() => {
    if (messageId) {
      selectMessage(messageId)
    }
  }, [messageId, selectMessage])

  if (isLoading || !selectedMessage) {
    return (
      <div className="flex justify-center items-center h-64">
        <LoadingSpinner />
      </div>
    )
  }

  const handleReply = (type: 'reply' | 'reply-all') => {
    setReplyType(type)
    setShowReplyForm(true)
  }

  const handleForward = () => {
    setShowForwardForm(true)
  }

  const handleStar = async () => {
    try {
      await toggleStar(selectedMessage.id)
      toast.success(selectedMessage.isStarred ? '별표 해제' : '별표 표시')
    } catch (error) {
      toast.error('별표 처리에 실패했습니다.')
    }
  }

  const handleDelete = async () => {
    if (window.confirm('이 메일을 삭제하시겠습니까?')) {
      try {
        await deleteMessage(selectedMessage.id)
        toast.success('메일이 삭제되었습니다.')
        navigate(-1)
      } catch (error) {
        toast.error('삭제에 실패했습니다.')
      }
    }
  }

  const handleMarkUnread = async () => {
    try {
      await markAsUnread(selectedMessage.id)
      toast.success('읽지 않음으로 표시')
    } catch (error) {
      toast.error('처리에 실패했습니다.')
    }
  }

  const formatDate = (dateString: string) => {
    return new Date(dateString).toLocaleString('ko-KR')
  }

  return (
    <div className="max-w-4xl mx-auto p-6">
      {/* Header */}
      <div className="flex items-center justify-between mb-6">
        <button
          onClick={() => navigate(-1)}
          className="flex items-center text-gray-600 hover:text-gray-900"
        >
          <svg className="w-5 h-5 mr-1" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M15 19l-7-7 7-7"
            />
          </svg>
          뒤로
        </button>

        <div className="flex items-center space-x-2">
          {/* Reply Button */}
          <button
            onClick={() => handleReply('reply')}
            className="px-3 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-blue-500"
          >
            답장
          </button>

          {/* Reply All Button */}
          <button
            onClick={() => handleReply('reply-all')}
            className="px-3 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-blue-500"
          >
            전체답장
          </button>

          {/* Forward Button */}
          <button
            onClick={handleForward}
            className="px-3 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-blue-500"
          >
            전달
          </button>

          {/* Star Button */}
          <button
            onClick={handleStar}
            className={`p-2 rounded-md ${
              selectedMessage.isStarred
                ? 'text-yellow-500 bg-yellow-50 hover:bg-yellow-100'
                : 'text-gray-400 bg-white hover:bg-gray-50 border border-gray-300'
            }`}
          >
            <svg
              className="w-5 h-5"
              fill={selectedMessage.isStarred ? 'currentColor' : 'none'}
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M11.049 2.927c.3-.921 1.603-.921 1.902 0l1.519 4.674a1 1 0 00.95.69h4.915c.969 0 1.371 1.24.588 1.81l-3.976 2.888a1 1 0 00-.363 1.118l1.518 4.674c.3.922-.755 1.688-1.538 1.118l-3.976-2.888a1 1 0 00-1.176 0l-3.976 2.888c-.783.57-1.838-.197-1.538-1.118l1.518-4.674a1 1 0 00-.363-1.118l-3.976-2.888c-.784-.57-.38-1.81.588-1.81h4.914a1 1 0 00.951-.69l1.519-4.674z"
              />
            </svg>
          </button>

          {/* Mark as Unread Button */}
          <button
            onClick={handleMarkUnread}
            className="p-2 text-gray-400 bg-white border border-gray-300 rounded-md hover:bg-gray-50"
          >
            <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M3 8l7.89 4.26a2 2 0 002.22 0L21 8M5 19h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z"
              />
            </svg>
          </button>

          {/* Delete Button */}
          <button
            onClick={handleDelete}
            className="p-2 text-red-400 bg-white border border-gray-300 rounded-md hover:bg-red-50 hover:text-red-600"
          >
            <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"
              />
            </svg>
          </button>
        </div>
      </div>

      {/* Message Content */}
      <div className="bg-white shadow rounded-lg">
        <div className="p-6">
          {/* Subject */}
          <h1 className="text-2xl font-bold text-gray-900 mb-4">
            {selectedMessage.subject || '(제목 없음)'}
          </h1>

          {/* Message Info */}
          <div className="space-y-3 mb-6 pb-6 border-b border-gray-200">
            <div className="flex items-center text-sm text-gray-600">
              <span className="font-medium text-gray-900 mr-2">보낸사람:</span>
              {selectedMessage.fromName ||
                selectedMessage.from ||
                selectedMessage.fromAddress ||
                '(보낸사람 없음)'}
            </div>

            <div className="flex items-center text-sm text-gray-600">
              <span className="font-medium text-gray-900 mr-2">받는사람:</span>
              {(selectedMessage.toAddresses || selectedMessage.to || []).join(', ') ||
                '(받는사람 없음)'}
            </div>

            {(selectedMessage.ccAddresses || selectedMessage.cc) &&
              (selectedMessage.ccAddresses || selectedMessage.cc)!.length > 0 && (
                <div className="flex items-center text-sm text-gray-600">
                  <span className="font-medium text-gray-900 mr-2">참조:</span>
                  {(selectedMessage.ccAddresses || selectedMessage.cc)!.join(', ')}
                </div>
              )}

            <div className="flex items-center text-sm text-gray-600">
              <span className="font-medium text-gray-900 mr-2">날짜:</span>
              {formatDate(selectedMessage.receivedAt)}
            </div>

            {selectedMessage.attachments && selectedMessage.attachments.length > 0 && (
              <div className="flex items-center text-sm text-gray-600">
                <span className="font-medium text-gray-900 mr-2">첨부파일:</span>
                <span className="text-blue-600">{selectedMessage.attachments.length}개 파일</span>
              </div>
            )}
          </div>

          {/* Message Body */}
          <div className="prose max-w-none">
            <div className="whitespace-pre-wrap text-gray-900 leading-relaxed">
              {selectedMessage.bodyText || selectedMessage.body || '(내용 없음)'}
            </div>
          </div>

          {/* Attachments */}
          {selectedMessage.attachments && selectedMessage.attachments.length > 0 && (
            <div className="mt-6 pt-6 border-t border-gray-200">
              <h3 className="text-lg font-medium text-gray-900 mb-3">첨부파일</h3>
              <div className="space-y-2">
                {selectedMessage.attachments.map((attachment) => (
                  <div
                    key={attachment.id}
                    className="flex items-center justify-between p-3 bg-gray-50 rounded-md"
                  >
                    <div className="flex items-center">
                      <svg
                        className="w-5 h-5 text-gray-400 mr-2"
                        fill="none"
                        stroke="currentColor"
                        viewBox="0 0 24 24"
                      >
                        <path
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          strokeWidth={2}
                          d="M15.172 7l-6.586 6.586a2 2 0 102.828 2.828l6.414-6.586a4 4 0 00-5.656-5.656l-6.415 6.585a6 6 0 108.486 8.486L20.5 13"
                        />
                      </svg>
                      <span className="text-sm font-medium text-gray-900">
                        {attachment.displayName || attachment.filename || '파일'}
                      </span>
                      <span className="text-xs text-gray-500 ml-2">
                        (
                        {attachment.formattedSize ||
                          (attachment.size
                            ? `${(attachment.size / 1024).toFixed(1)} KB`
                            : '크기 불명')}
                        )
                      </span>
                    </div>
                    <button
                      onClick={async () => {
                        try {
                          const filename =
                            attachment.displayName || attachment.filename || 'download'
                          await typedApi.attachment.downloadFile(attachment.id, filename)
                          toast.success('파일 다운로드가 시작되었습니다.')
                        } catch (error) {
                          toast.error('파일 다운로드에 실패했습니다.')
                        }
                      }}
                      className="text-sm text-blue-600 hover:text-blue-800"
                    >
                      다운로드
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Reply Form Modal */}
      {showReplyForm && (
        <ReplyModal
          message={selectedMessage}
          type={replyType}
          onClose={() => setShowReplyForm(false)}
        />
      )}

      {/* Forward Form Modal */}
      {showForwardForm && (
        <ForwardModal message={selectedMessage} onClose={() => setShowForwardForm(false)} />
      )}
    </div>
  )
}

// Reply Modal Component
function ReplyModal({
  message,
  type,
  onClose,
}: {
  message: any
  type: 'reply' | 'reply-all'
  onClose: () => void
}) {
  const navigate = useNavigate()
  const { replyToMessage, replyAllToMessage } = useMailStore()
  const [formData, setFormData] = useState({
    subject: message.subject.startsWith('Re:') ? message.subject : `Re: ${message.subject}`,
    body: '',
  })
  const [isSubmitting, setIsSubmitting] = useState(false)

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setIsSubmitting(true)

    try {
      const replyData = {
        originalMessageId: message.id,
        subject: formData.subject,
        bodyText: formData.body,
      }

      if (type === 'reply') {
        await replyToMessage(replyData)
        toast.success('답장이 발송되었습니다!')
      } else {
        await replyAllToMessage(replyData)
        toast.success('전체 답장이 발송되었습니다!')
      }

      onClose()
      navigate('/mailbox/sent')
    } catch (error) {
      toast.error('답장 발송에 실패했습니다.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div className="bg-white rounded-lg p-6 w-full max-w-2xl max-h-[80vh] overflow-y-auto">
        <div className="flex justify-between items-center mb-4">
          <h2 className="text-xl font-bold">{type === 'reply' ? '답장' : '전체 답장'}</h2>
          <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M6 18L18 6M6 6l12 12"
              />
            </svg>
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">제목</label>
            <input
              type="text"
              value={formData.subject}
              onChange={(e) => setFormData((prev) => ({ ...prev, subject: e.target.value }))}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring-blue-500 focus:border-blue-500"
              required
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">내용</label>
            <textarea
              value={formData.body}
              onChange={(e) => setFormData((prev) => ({ ...prev, body: e.target.value }))}
              rows={12}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring-blue-500 focus:border-blue-500"
              placeholder="답장 내용을 입력하세요..."
              required
            />
          </div>

          <div className="flex justify-end space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50"
            >
              취소
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-4 py-2 text-sm font-medium text-white bg-blue-600 border border-transparent rounded-md hover:bg-blue-700 disabled:opacity-50"
            >
              {isSubmitting ? '발송 중...' : '답장 보내기'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

// Forward Modal Component
function ForwardModal({ message, onClose }: { message: any; onClose: () => void }) {
  const navigate = useNavigate()
  const { forwardMessage } = useMailStore()
  const [formData, setFormData] = useState({
    to: [] as string[],
    cc: [] as string[],
    subject: message.subject.startsWith('Fwd:') ? message.subject : `Fwd: ${message.subject}`,
    body: '',
  })
  const [toInput, setToInput] = useState('')
  const [ccInput, setCcInput] = useState('')
  const [showCC, setShowCC] = useState(false)
  const [isSubmitting, setIsSubmitting] = useState(false)

  const isValidEmail = (email: string) => {
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
    return emailRegex.test(email)
  }

  const handleEmailInputKeyDown = (e: React.KeyboardEvent<HTMLInputElement>, type: 'to' | 'cc') => {
    if (e.key === 'Enter' || e.key === ',') {
      e.preventDefault()
      const input = e.currentTarget.value.trim()
      if (input && isValidEmail(input)) {
        setFormData((prev) => ({
          ...prev,
          [type]: [...prev[type], input],
        }))

        if (type === 'to') setToInput('')
        else setCcInput('')
      } else if (input) {
        toast.error('유효한 이메일 주소를 입력해주세요.')
      }
    }
  }

  const removeEmail = (email: string, type: 'to' | 'cc') => {
    setFormData((prev) => ({
      ...prev,
      [type]: prev[type].filter((e) => e !== email),
    }))
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()

    if (formData.to.length === 0) {
      toast.error('받는 사람을 입력해주세요.')
      return
    }

    setIsSubmitting(true)

    try {
      await forwardMessage({
        originalMessageId: message.id,
        toAddresses: formData.to,
        ccAddresses: formData.cc,
        subject: formData.subject,
        bodyText: formData.body,
      })

      toast.success('메일이 전달되었습니다!')
      onClose()
      navigate('/mailbox/sent')
    } catch (error) {
      toast.error('메일 전달에 실패했습니다.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
      <div className="bg-white rounded-lg p-6 w-full max-w-2xl max-h-[80vh] overflow-y-auto">
        <div className="flex justify-between items-center mb-4">
          <h2 className="text-xl font-bold">메일 전달</h2>
          <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M6 18L18 6M6 6l12 12"
              />
            </svg>
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          {/* To Field */}
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">받는사람 *</label>
            <div className="border border-gray-300 rounded-md p-2 focus-within:ring-2 focus-within:ring-blue-500 focus-within:border-blue-500">
              <div className="flex flex-wrap gap-2 mb-2">
                {formData.to.map((email, index) => (
                  <span
                    key={index}
                    className="inline-flex items-center px-2 py-1 text-sm bg-blue-100 text-blue-800 rounded"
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
                className="w-full border-none outline-none text-sm"
              />
            </div>
            <button
              type="button"
              onClick={() => setShowCC(!showCC)}
              className="mt-1 text-sm text-gray-600 hover:text-gray-900"
            >
              참조
            </button>
          </div>

          {/* CC Field */}
          {showCC && (
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">참조</label>
              <div className="border border-gray-300 rounded-md p-2 focus-within:ring-2 focus-within:ring-blue-500 focus-within:border-blue-500">
                <div className="flex flex-wrap gap-2 mb-2">
                  {formData.cc.map((email, index) => (
                    <span
                      key={index}
                      className="inline-flex items-center px-2 py-1 text-sm bg-gray-100 text-gray-800 rounded"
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
                  className="w-full border-none outline-none text-sm"
                />
              </div>
            </div>
          )}

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">제목</label>
            <input
              type="text"
              value={formData.subject}
              onChange={(e) => setFormData((prev) => ({ ...prev, subject: e.target.value }))}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring-blue-500 focus:border-blue-500"
              required
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">내용</label>
            <textarea
              value={formData.body}
              onChange={(e) => setFormData((prev) => ({ ...prev, body: e.target.value }))}
              rows={8}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:ring-blue-500 focus:border-blue-500"
              placeholder="전달 메시지를 입력하세요..."
            />
          </div>

          <div className="flex justify-end space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50"
            >
              취소
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-4 py-2 text-sm font-medium text-white bg-blue-600 border border-transparent rounded-md hover:bg-blue-700 disabled:opacity-50"
            >
              {isSubmitting ? '전달 중...' : '전달하기'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
