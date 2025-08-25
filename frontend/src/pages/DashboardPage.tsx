import {
  ChartBarIcon,
  ClockIcon,
  EnvelopeIcon,
  MagnifyingGlassIcon,
  StarIcon,
  UserGroupIcon,
} from '@heroicons/react/24/outline'
import { formatDistanceToNow } from 'date-fns'
import { ko } from 'date-fns/locale'
import { useCallback, useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useDashboardTranslation, useMailTranslation, useUserTranslation } from '../hooks/useTranslation'
import { mailApiService } from '../services/api/mailApi'
import { useAuthStore } from '../stores/authStore'
import { useMailStore } from '../stores/mailStore'
import { useNotificationStore } from '../stores/notificationStore'

interface RecentMessage {
  id: string
  subject: string
  from: string
  fromAddress: string
  receivedAt: string
  isRead: boolean
}

interface DashboardStats {
  totalMessages: number
  unreadMessages: number
  sentToday: number
  drafts: number
}

export default function DashboardPage() {
  const navigate = useNavigate()
  const { t: tDashboard } = useDashboardTranslation()
  const { t: tMail } = useMailTranslation()
  const { t: tUser } = useUserTranslation()
  const { user } = useAuthStore()
  const { mailboxes, fetchMailboxes, isLoading: isLoadingMailboxes } = useMailStore()
  const { unreadCount } = useNotificationStore()
  const [recentMessages, setRecentMessages] = useState<RecentMessage[]>([])
  const [stats, setStats] = useState<DashboardStats>({
    totalMessages: 0,
    unreadMessages: 0,
    sentToday: 0,
    drafts: 0,
  })
  const [isLoadingRecent, setIsLoadingRecent] = useState(false)
  const [isInitialized, setIsInitialized] = useState(false)

  const calculateStats = useCallback(() => {
    const totalMessages = mailboxes.reduce((sum, mailbox) => sum + (mailbox.messageCount || 0), 0)
    const unreadMessages = mailboxes.reduce((sum, mailbox) => sum + (mailbox.unreadCount || 0), 0)
    const draftsMailbox = mailboxes.find((m) => m.type === 'DRAFTS')
    const drafts = draftsMailbox?.messageCount || 0

    setStats({
      totalMessages,
      unreadMessages,
      sentToday: 0, // This would need a separate API call to get today's sent count
      drafts,
    })
  }, [mailboxes])

  const fetchRecentMessages = useCallback(async () => {
    setIsLoadingRecent(true)
    try {
      const inboxMailbox = mailboxes.find((m) => m.type === 'INBOX')
      if (inboxMailbox) {
        const responseData = await mailApiService.getMessages({
          mailboxId: inboxMailbox.id,
          page: 0, // api는 0-based
          size: 5,
        })
        const messagesData = responseData.content || []
        // MessageDto를 RecentMessage로 변환
        const recentMessages: RecentMessage[] = messagesData.slice(0, 5).map((msg) => ({
          id: msg.id,
          subject: msg.subject,
          from: msg.fromAddress,
          fromAddress: msg.fromAddress,
          receivedAt: msg.receivedAt || msg.createdAt || '',
          isRead: msg.isRead,
        }))
        setRecentMessages(recentMessages)
      }
    } catch (error) {
      console.error('Failed to fetch recent messages:', error)
    } finally {
      setIsLoadingRecent(false)
    }
  }, [mailboxes])

  // 초기 로드 시 한 번만 mailboxes를 가져옴
  useEffect(() => {
    if (!isInitialized) {
      fetchMailboxes()
      setIsInitialized(true)
    }
  }, []) // 의도적으로 빈 dependency 배열 사용 - 한 번만 실행
  // eslint-disable-next-line react-hooks/exhaustive-deps

  // mailboxes가 업데이트되면 통계 계산 및 최근 메시지 가져오기
  useEffect(() => {
    if (mailboxes.length > 0) {
      calculateStats()
      fetchRecentMessages()
    }
  }, [mailboxes.length]) // mailboxes.length만 의존성으로 사용
  // eslint-disable-next-line react-hooks/exhaustive-deps

  const getMailboxIcon = (type: string) => {
    switch (type) {
      case 'INBOX':
        return '📥'
      case 'SENT':
        return '📤'
      case 'DRAFTS':
        return '📝'
      case 'TRASH':
        return '🗑️'
      default:
        return '📁'
    }
  }

  const getMailboxDisplayName = (type: string, name: string) => {
    switch (type) {
      case 'INBOX':
        return tMail('inbox')
      case 'SENT':
        return tMail('sent')
      case 'DRAFTS':
        return tMail('drafts')
      case 'TRASH':
        return tMail('trash')
      default:
        return name
    }
  }

  const navigateToMailbox = (mailbox: any) => {
    const typeMap: { [key: string]: string } = {
      INBOX: 'inbox',
      SENT: 'sent',
      DRAFTS: 'drafts',
      TRASH: 'trash',
    }
    const urlType = typeMap[mailbox.type] || 'inbox'
    navigate(`/mailbox/${urlType}`)
  }

  const handleQuickAction = (action: string) => {
    switch (action) {
      case 'compose':
        navigate('/compose')
        break
      case 'search':
        navigate('/mailbox/inbox')
        // Could trigger search mode here
        break
      case 'contacts':
        // Navigate to contacts when implemented
        navigate('/mailbox/inbox')
        break
    }
  }

  // 초기 로딩 상태 표시
  if (isLoadingMailboxes && mailboxes.length === 0) {
    return (
      <div className="flex h-screen items-center justify-center">
        <div className="text-center">
          <div className="mx-auto h-12 w-12 animate-spin rounded-full border-gray-900 border-b-2"></div>
          <p className="mt-4 text-gray-600">{tDashboard('loadingMailboxes')}</p>
        </div>
      </div>
    )
  }

  return (
    <div className="mx-auto max-w-7xl p-6">
      {/* Welcome Section */}
      <div className="mb-8">
        <h1 className="mb-2 font-bold text-3xl text-gray-900">
                              {tDashboard('welcome', { name: user?.name || tUser('unknownUser') })}
      </h1>
      <p className="text-gray-600">{tDashboard('subtitle')}</p>
      </div>

      {/* Stats Cards */}
      <div className="mb-8 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-lg border border-gray-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-gray-600 text-sm">{tDashboard('totalMail')}</p>
              <p className="font-bold text-2xl text-gray-900">{stats.totalMessages}</p>
            </div>
            <div className="rounded-lg bg-blue-100 p-3">
              <EnvelopeIcon className="h-6 w-6 text-blue-600" />
            </div>
          </div>
        </div>

        <div className="rounded-lg border border-gray-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-gray-600 text-sm">{tDashboard('unreadMail')}</p>
              <p className="font-bold text-2xl text-gray-900">{stats.unreadMessages}</p>
            </div>
            <div className="rounded-lg bg-red-100 p-3">
              <EnvelopeIcon className="h-6 w-6 text-red-600" />
            </div>
          </div>
        </div>

        <div className="rounded-lg border border-gray-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-gray-600 text-sm">{tDashboard('drafts')}</p>
              <p className="font-bold text-2xl text-gray-900">{stats.drafts}</p>
            </div>
            <div className="rounded-lg bg-yellow-100 p-3">
              <ClockIcon className="h-6 w-6 text-yellow-600" />
            </div>
          </div>
        </div>

        <div className="rounded-lg border border-gray-200 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-gray-600 text-sm">{tDashboard('notifications')}</p>
              <p className="font-bold text-2xl text-gray-900">{unreadCount}</p>
            </div>
            <div className="rounded-lg bg-purple-100 p-3">
              <ChartBarIcon className="h-6 w-6 text-purple-600" />
            </div>
          </div>
        </div>
      </div>

      {/* Mailboxes */}
      <div className="mb-8 grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-4">
        {mailboxes.map((mailbox) => (
          <div
            key={mailbox.id}
            className="group cursor-pointer rounded-lg border border-gray-200 bg-white p-6 shadow-sm transition-all hover:shadow-md"
            onClick={() => navigateToMailbox(mailbox)}
          >
            <div className="flex items-center justify-between">
              <div className="flex items-center">
                <span className="mr-3 text-2xl">{getMailboxIcon(mailbox.type)}</span>
                <div>
                  <h3 className="font-semibold text-gray-900 transition-colors group-hover:text-blue-600">
                    {getMailboxDisplayName(mailbox.type, mailbox.name)}
                  </h3>
                  <p className="text-gray-500 text-sm">{tDashboard('mailCount', { count: mailbox.messageCount || 0 })}</p>
                </div>
              </div>
              {(mailbox.unreadCount || 0) > 0 && (
                <span className="rounded-full bg-blue-600 px-2 py-1 text-white text-xs">
                  {mailbox.unreadCount || 0}
                </span>
              )}
            </div>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        {/* Recent Messages */}
        <div className="rounded-lg border border-gray-200 bg-white shadow-sm">
          <div className="border-gray-200 border-b px-6 py-4">
            <h2 className="font-semibold text-gray-900 text-lg">{tDashboard('recentMessages')}</h2>
          </div>
          <div className="divide-y divide-gray-100">
            {isLoadingRecent ? (
              <div className="p-6 text-center">
                <div className="mx-auto h-8 w-8 animate-spin rounded-full border-gray-900 border-b-2"></div>
                <p className="mt-2 text-gray-500 text-sm">{tDashboard('loading')}</p>
              </div>
            ) : recentMessages.length > 0 ? (
              recentMessages.map((message) => (
                <div
                  key={message.id}
                  className="cursor-pointer p-4 transition-colors hover:bg-gray-50"
                  onClick={() => navigate(`/mailbox/inbox?messageId=${message.id}`)}
                >
                  <div className="flex items-start space-x-3">
                    <div className="flex-shrink-0">
                      <div className="flex h-10 w-10 items-center justify-center rounded-full bg-gradient-to-br from-blue-500 to-blue-600 font-semibold text-white">
                        {message.from?.charAt(0).toUpperCase() || 'U'}
                      </div>
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center justify-between">
                        <p
                          className={`truncate font-medium text-sm ${!message.isRead ? 'text-gray-900' : 'text-gray-600'}`}
                        >
                          {message.from || tDashboard('unknownSender')}
                        </p>
                        <span className="text-gray-500 text-xs">
                          {formatDistanceToNow(new Date(message.receivedAt), {
                            addSuffix: true,
                            locale: ko,
                          })}
                        </span>
                      </div>
                      <p
                        className={`truncate text-sm ${!message.isRead ? 'font-medium text-gray-900' : 'text-gray-600'}`}
                      >
                        {message.subject || '(No Subject)'}
                      </p>
                    </div>
                  </div>
                </div>
              ))
            ) : (
              <div className="p-6 text-center text-gray-500">
                <EnvelopeIcon className="mx-auto mb-2 h-12 w-12 text-gray-300" />
                <p className="text-sm">No recent messages</p>
              </div>
            )}
          </div>
          {recentMessages.length > 0 && (
            <div className="border-gray-200 border-t px-6 py-3">
              <button
                onClick={() => navigate('/mail/inbox')}
                className="font-medium text-blue-600 text-sm hover:text-blue-800"
              >
                View All Messages →
              </button>
            </div>
          )}
        </div>

        {/* Quick Actions */}
        <div className="rounded-lg border border-gray-200 bg-white shadow-sm">
          <div className="border-gray-200 border-b px-6 py-4">
            <h2 className="font-semibold text-gray-900 text-lg">{tDashboard('quickActions')}</h2>
          </div>
          <div className="space-y-3 p-6">
            <button
              onClick={() => handleQuickAction('compose')}
              className="group flex w-full items-center space-x-3 rounded-lg bg-blue-50 p-4 transition-colors hover:bg-blue-100"
            >
              <div className="flex-shrink-0">
                <EnvelopeIcon className="h-5 w-5 text-blue-600 group-hover:text-blue-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="font-medium text-gray-900 text-sm">{tDashboard('composeMail')}</p>
                <p className="text-gray-500 text-xs">Create a new email</p>
              </div>
            </button>

            <button
              onClick={() => handleQuickAction('search')}
              className="group flex w-full items-center space-x-3 rounded-lg bg-green-50 p-4 transition-colors hover:bg-green-100"
            >
              <div className="flex-shrink-0">
                <MagnifyingGlassIcon className="h-5 w-5 text-green-600 group-hover:text-green-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="font-medium text-gray-900 text-sm">{tDashboard('searchMail')}</p>
                <p className="text-gray-500 text-xs">Search for emails</p>
              </div>
            </button>

            <button
              onClick={() => handleQuickAction('contacts')}
              className="group flex w-full items-center space-x-3 rounded-lg bg-yellow-50 p-4 transition-colors hover:bg-yellow-100"
            >
              <div className="flex-shrink-0">
                <UserGroupIcon className="h-5 w-5 text-yellow-600 group-hover:text-yellow-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="font-medium text-gray-900 text-sm">{tDashboard('manageContacts')}</p>
                <p className="text-gray-500 text-xs">Manage contacts</p>
              </div>
            </button>

            <button
              onClick={() => navigate('/mailbox/starred')}
              className="group flex w-full items-center space-x-3 rounded-lg bg-purple-50 p-4 transition-colors hover:bg-purple-100"
            >
              <div className="flex-shrink-0">
                <StarIcon className="h-5 w-5 text-purple-600 group-hover:text-purple-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="font-medium text-gray-900 text-sm">Important Mail</p>
                <p className="text-gray-500 text-xs">View starred messages</p>
              </div>
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
