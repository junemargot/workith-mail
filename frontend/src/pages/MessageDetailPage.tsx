import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import { useNavigate, useParams } from 'react-router-dom'
import { useMessageDetailTranslation } from '../hooks/useTranslation'
import i18next from 'i18next'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import api from '../services/api/index'
import { useMailStore } from '../stores/mailStore'

export default function MessageDetailPage() {
  const { messageId } = useParams<{ messageId: string }>()
  const navigate = useNavigate()
  const { t: tMessageDetail } = useMessageDetailTranslation()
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
      <div className="flex h-64 items-center justify-center">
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
      toast.success(selectedMessage.isStarred ? tMessageDetail('starRemoved') : tMessageDetail('starAdded'))
    } catch (_error) {
      toast.error(tMessageDetail('starError'))
    }
  }

  const handleDelete = async () => {
    if (window.confirm(tMessageDetail('deleteConfirm'))) {
      try {
        await deleteMessage(selectedMessage.id)
        toast.success(tMessageDetail('deleteSuccess'))
        navigate(-1)
      } catch (_error) {
        toast.error(tMessageDetail('deleteError'))
      }
    }
  }

  const handleMarkUnread = async () => {
          try {
        await markAsUnread(selectedMessage.id)
        toast.success(tMessageDetail('markUnreadSuccess'))
      } catch (_error) {
        toast.error(tMessageDetail('markUnreadError'))
    }
  }

  const formatDate = (dateString: string) => {
    const currentLocale = i18next.language === 'ko' ? 'ko-KR' : 'en-US'
    return new Date(dateString).toLocaleString(currentLocale)
  }

  return (
    <div className="mx-auto max-w-4xl p-6">
      {/* Header */}
      <div className="mb-6 flex items-center justify-between">
        <button
          onClick={() => navigate(-1)}
          className="flex items-center text-gray-600 hover:text-gray-900"
        >
          <svg className="mr-1 h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M15 19l-7-7 7-7"
            />
          </svg>
          {tMessageDetail('back')}
        </button>

        <div className="flex items-center space-x-2">
          {/* Reply Button */}
          <button
            onClick={() => handleReply('reply')}
            className="rounded-md border border-gray-300 bg-white px-3 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
          >
            {tMessageDetail('reply')}
          </button>

          {/* Reply All Button */}
          <button
            onClick={() => handleReply('reply-all')}
            className="rounded-md border border-gray-300 bg-white px-3 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
          >
            {tMessageDetail('replyAll')}
          </button>

          {/* Forward Button */}
          <button
            onClick={handleForward}
            className="rounded-md border border-gray-300 bg-white px-3 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
          >
            {tMessageDetail('forward')}
          </button>

          {/* Star Button */}
          <button
            onClick={handleStar}
            className={`rounded-md p-2 ${
              selectedMessage.isStarred
                ? 'bg-yellow-50 text-yellow-500 hover:bg-yellow-100'
                : 'border border-gray-300 bg-white text-gray-400 hover:bg-gray-50'
            }`}
          >
            <svg
              className="h-5 w-5"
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
            className="rounded-md border border-gray-300 bg-white p-2 text-gray-400 hover:bg-gray-50"
                            title={tMessageDetail('markAsUnread')}
          >
            <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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
            className="rounded-md border border-gray-300 bg-white p-2 text-red-400 hover:bg-red-50 hover:text-red-600"
            title={tMessageDetail('delete')}
          >
            <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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
      <div className="rounded-lg bg-white shadow">
        <div className="p-6">
          {/* Subject */}
          <h1 className="mb-4 font-bold text-2xl text-gray-900">
            {selectedMessage.subject || tMessageDetail('noSubject')}
          </h1>

          {/* Message Info */}
          <div className="mb-6 space-y-3 border-gray-200 border-b pb-6">
            <div className="flex items-center text-gray-600 text-sm">
              <span className="mr-2 font-medium text-gray-900">{tMessageDetail('from')}</span>
              {selectedMessage.fromName ||
                selectedMessage.from ||
                                  selectedMessage.fromAddress ||
                  tMessageDetail('noSender')}
            </div>

            <div className="flex items-center text-gray-600 text-sm">
              <span className="mr-2 font-medium text-gray-900">{tMessageDetail('to')}</span>
              {(selectedMessage.toAddresses || selectedMessage.to || []).join(', ') ||
                                  tMessageDetail('noRecipient')}
            </div>

            {(selectedMessage.ccAddresses || selectedMessage.cc) &&
              ((selectedMessage.ccAddresses || selectedMessage.cc)?.length ?? 0) > 0 && (
                <div className="flex items-center text-gray-600 text-sm">
                  <span className="mr-2 font-medium text-gray-900">{tMessageDetail('cc')}</span>
                  {(selectedMessage.ccAddresses || selectedMessage.cc)?.join(', ')}
                </div>
              )}

            <div className="flex items-center text-gray-600 text-sm">
              <span className="mr-2 font-medium text-gray-900">{tMessageDetail('date')}</span>
              {formatDate(selectedMessage.receivedAt)}
            </div>

            {selectedMessage.attachments && selectedMessage.attachments.length > 0 && (
              <div className="flex items-center text-gray-600 text-sm">
                <span className="mr-2 font-medium text-gray-900">{tMessageDetail('attachments')}:</span>
                                  <span className="text-blue-600">{tMessageDetail('attachmentCount', { count: selectedMessage.attachments.length })}</span>
              </div>
            )}
          </div>

          {/* Message Body */}
          <div className="prose max-w-none">
            <div className="whitespace-pre-wrap text-gray-900 leading-relaxed">
              {selectedMessage.bodyText || selectedMessage.body || tMessageDetail('noContent')}
            </div>
          </div>

          {/* Attachments */}
          {selectedMessage.attachments && selectedMessage.attachments.length > 0 && (
            <div className="mt-6 border-gray-200 border-t pt-6">
              <h3 className="mb-3 font-medium text-gray-900 text-lg">{tMessageDetail('attachments')}</h3>
              <div className="space-y-2">
                {selectedMessage.attachments.map((attachment) => (
                  <div
                    key={attachment.id}
                    className="flex items-center justify-between rounded-md bg-gray-50 p-3"
                  >
                    <div className="flex items-center">
                      <svg
                        className="mr-2 h-5 w-5 text-gray-400"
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
                      <span className="font-medium text-gray-900 text-sm">
                        {attachment.displayName || attachment.filename || tMessageDetail('file')}
                      </span>
                      <span className="ml-2 text-gray-500 text-xs">
                        (
                        {attachment.formattedSize ||
                          (attachment.size
                            ? `${(attachment.size / 1024).toFixed(1)} KB`
                            : tMessageDetail('unknownSize'))}
                        )
                      </span>
                    </div>
                    <button
                      onClick={async () => {
                        try {
                          const filename =
                            attachment.displayName || attachment.filename || 'download'
                          await api.attachment.downloadFile(attachment.id, filename)
                          toast.success(tMessageDetail('downloadSuccess'))
                        } catch (_error) {
                          toast.error(tMessageDetail('downloadError'))
                        }
                      }}
                      className="text-blue-600 text-sm hover:text-blue-800"
                    >
                      {tMessageDetail('download')}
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
  const { t: tMessageDetail } = useMessageDetailTranslation()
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
        toast.success(tMessageDetail('modals.replySuccess'))
      } else {
        await replyAllToMessage(replyData)
        toast.success(tMessageDetail('modals.replyAllSuccess'))
      }

      onClose()
      navigate('/mailbox/sent')
    } catch (_error) {
      toast.error(tMessageDetail('modals.replyError'))
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
      <div className="max-h-[80vh] w-full max-w-2xl overflow-y-auto rounded-lg bg-white p-6">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="font-bold text-xl">{type === 'reply' ? tMessageDetail('modals.reply') : tMessageDetail('modals.replyAll')}</h2>
          <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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
            <label className="mb-1 block font-medium text-gray-700 text-sm">{tMessageDetail('modals.subject')}</label>
            <input
              type="text"
              value={formData.subject}
              onChange={(e) => setFormData((prev) => ({ ...prev, subject: e.target.value }))}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:border-blue-500 focus:ring-blue-500"
              required
            />
          </div>

          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">{tMessageDetail('modals.content')}</label>
            <textarea
              value={formData.body}
              onChange={(e) => setFormData((prev) => ({ ...prev, body: e.target.value }))}
              rows={12}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:border-blue-500 focus:ring-blue-500"
              placeholder={tMessageDetail('modals.replyPlaceholder')}
              required
            />
          </div>

          <div className="flex justify-end space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50"
            >
              {tMessageDetail('modals.cancel')}
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {isSubmitting ? tMessageDetail('modals.sending') : tMessageDetail('modals.send')}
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
  const { t: tMessageDetail } = useMessageDetailTranslation()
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
        toast.error(tMessageDetail('modals.invalidEmail'))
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
      toast.error(tMessageDetail('modals.toRequired'))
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

      toast.success(tMessageDetail('modals.forwardSuccess'))
      onClose()
      navigate('/mailbox/sent')
    } catch (_error) {
      toast.error(tMessageDetail('modals.forwardError'))
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
      <div className="max-h-[80vh] w-full max-w-2xl overflow-y-auto rounded-lg bg-white p-6">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="font-bold text-xl">{tMessageDetail('modals.forward')}</h2>
          <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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
            <label className="mb-1 block font-medium text-gray-700 text-sm">{tMessageDetail('modals.to')}</label>
            <div className="rounded-md border border-gray-300 p-2 focus-within:border-blue-500 focus-within:ring-2 focus-within:ring-blue-500">
              <div className="mb-2 flex flex-wrap gap-2">
                {formData.to.map((email, index) => (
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
                placeholder={tMessageDetail('modals.emailPlaceholder')}
                className="w-full border-none text-sm outline-none"
              />
            </div>
            <button
              type="button"
              onClick={() => setShowCC(!showCC)}
              className="mt-1 text-gray-600 text-sm hover:text-gray-900"
            >
              {tMessageDetail('modals.cc')}
            </button>
          </div>

          {/* CC Field */}
          {showCC && (
            <div>
              <label className="mb-1 block font-medium text-gray-700 text-sm">{tMessageDetail('modals.cc')}</label>
              <div className="rounded-md border border-gray-300 p-2 focus-within:border-blue-500 focus-within:ring-2 focus-within:ring-blue-500">
                <div className="mb-2 flex flex-wrap gap-2">
                  {formData.cc.map((email, index) => (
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
                  placeholder={tMessageDetail('modals.ccPlaceholder')}
                  className="w-full border-none text-sm outline-none"
                />
              </div>
            </div>
          )}

          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">{tMessageDetail('modals.subject')}</label>
            <input
              type="text"
              value={formData.subject}
              onChange={(e) => setFormData((prev) => ({ ...prev, subject: e.target.value }))}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:border-blue-500 focus:ring-blue-500"
              required
            />
          </div>

          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">{tMessageDetail('modals.content')}</label>
            <textarea
              value={formData.body}
              onChange={(e) => setFormData((prev) => ({ ...prev, body: e.target.value }))}
              rows={8}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:border-blue-500 focus:ring-blue-500"
              placeholder={tMessageDetail('modals.forwardPlaceholder')}
            />
          </div>

          <div className="flex justify-end space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50"
            >
              {tMessageDetail('modals.cancel')}
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {isSubmitting ? tMessageDetail('modals.forwarding') : tMessageDetail('modals.forwardSend')}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
