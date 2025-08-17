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
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { typedApi } from '../services/typedApiClient'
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
  const { user } = useAuthStore()
  const { mailboxes, fetchMailboxes } = useMailStore()
  const { unreadCount } = useNotificationStore()
  const [recentMessages, setRecentMessages] = useState<RecentMessage[]>([])
  const [stats, setStats] = useState<DashboardStats>({
    totalMessages: 0,
    unreadMessages: 0,
    sentToday: 0,
    drafts: 0,
  })
  const [isLoadingRecent, setIsLoadingRecent] = useState(false)

  useEffect(() => {
    console.log('[DashboardPage] Fetching mailboxes on mount')
    fetchMailboxes()
  }, [])

  useEffect(() => {
    console.log('[DashboardPage] Mailboxes updated:', mailboxes.length, 'items')
    calculateStats()
    // Fetch recent messages only after mailboxes are loaded
    if (mailboxes.length > 0) {
      fetchRecentMessages()
    }
  }, [mailboxes])

  const fetchRecentMessages = async () => {
    setIsLoadingRecent(true)
    try {
      const inboxMailbox = mailboxes.find((m) => m.type === 'INBOX')
      if (inboxMailbox) {
        const responseData = await typedApi.mail.getMessages({
          mailboxId: inboxMailbox.id,
          page: 0, // typedApi는 0-based
          size: 5,
        })
        const messagesData = responseData.content || []
        // MessageDto를 RecentMessage로 변환
        const recentMessages: RecentMessage[] = messagesData.slice(0, 5).map(msg => ({
          id: msg.id,
          subject: msg.subject,
          from: msg.fromAddress,
          fromAddress: msg.fromAddress,
          receivedAt: msg.receivedAt || msg.createdAt || '',
          isRead: msg.isRead
        }))
        setRecentMessages(recentMessages)
      }
    } catch (error) {
      console.error('Failed to fetch recent messages:', error)
    } finally {
      setIsLoadingRecent(false)
    }
  }

  const calculateStats = () => {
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
  }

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
        return '받은메일함'
      case 'SENT':
        return '보낸메일함'
      case 'DRAFTS':
        return '임시보관함'
      case 'TRASH':
        return '휴지통'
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

  return (
    <div className="p-6 max-w-7xl mx-auto">
      {/* Welcome Section */}
      <div className="mb-8">
        <h1 className="text-3xl font-bold text-gray-900 mb-2">
          안녕하세요, {user?.name || '사용자'}님 👋
        </h1>
        <p className="text-gray-600">오늘도 효율적인 메일 관리를 시작해보세요.</p>
      </div>

      {/* Stats Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
        <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm text-gray-600">전체 메일</p>
              <p className="text-2xl font-bold text-gray-900">{stats.totalMessages}</p>
            </div>
            <div className="p-3 bg-blue-100 rounded-lg">
              <EnvelopeIcon className="h-6 w-6 text-blue-600" />
            </div>
          </div>
        </div>

        <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm text-gray-600">읽지 않은 메일</p>
              <p className="text-2xl font-bold text-gray-900">{stats.unreadMessages}</p>
            </div>
            <div className="p-3 bg-red-100 rounded-lg">
              <EnvelopeIcon className="h-6 w-6 text-red-600" />
            </div>
          </div>
        </div>

        <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm text-gray-600">임시보관</p>
              <p className="text-2xl font-bold text-gray-900">{stats.drafts}</p>
            </div>
            <div className="p-3 bg-yellow-100 rounded-lg">
              <ClockIcon className="h-6 w-6 text-yellow-600" />
            </div>
          </div>
        </div>

        <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm text-gray-600">알림</p>
              <p className="text-2xl font-bold text-gray-900">{unreadCount}</p>
            </div>
            <div className="p-3 bg-purple-100 rounded-lg">
              <ChartBarIcon className="h-6 w-6 text-purple-600" />
            </div>
          </div>
        </div>
      </div>

      {/* Mailboxes */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
        {mailboxes.map((mailbox) => (
          <div
            key={mailbox.id}
            className="bg-white p-6 rounded-lg shadow-sm border border-gray-200 hover:shadow-md transition-all cursor-pointer group"
            onClick={() => navigateToMailbox(mailbox)}
          >
            <div className="flex items-center justify-between">
              <div className="flex items-center">
                <span className="text-2xl mr-3">{getMailboxIcon(mailbox.type)}</span>
                <div>
                  <h3 className="font-semibold text-gray-900 group-hover:text-blue-600 transition-colors">
                    {getMailboxDisplayName(mailbox.type, mailbox.name)}
                  </h3>
                  <p className="text-sm text-gray-500">{mailbox.messageCount || 0}개 메일</p>
                </div>
              </div>
              {(mailbox.unreadCount || 0) > 0 && (
                <span className="bg-blue-600 text-white text-xs px-2 py-1 rounded-full">
                  {mailbox.unreadCount || 0}
                </span>
              )}
            </div>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Recent Messages */}
        <div className="bg-white rounded-lg shadow-sm border border-gray-200">
          <div className="px-6 py-4 border-b border-gray-200">
            <h2 className="text-lg font-semibold text-gray-900">최근 받은 메일</h2>
          </div>
          <div className="divide-y divide-gray-100">
            {isLoadingRecent ? (
              <div className="p-6 text-center">
                <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-gray-900 mx-auto"></div>
                <p className="mt-2 text-sm text-gray-500">로딩 중...</p>
              </div>
            ) : recentMessages.length > 0 ? (
              recentMessages.map((message) => (
                <div
                  key={message.id}
                  className="p-4 hover:bg-gray-50 cursor-pointer transition-colors"
                  onClick={() => navigate(`/mailbox/inbox?messageId=${message.id}`)}
                >
                  <div className="flex items-start space-x-3">
                    <div className="flex-shrink-0">
                      <div className="w-10 h-10 bg-gradient-to-br from-blue-500 to-blue-600 rounded-full flex items-center justify-center text-white font-semibold">
                        {message.from?.charAt(0).toUpperCase() || 'U'}
                      </div>
                    </div>
                    <div className="flex-1 min-w-0">
                      <div className="flex items-center justify-between">
                        <p
                          className={`text-sm font-medium truncate ${!message.isRead ? 'text-gray-900' : 'text-gray-600'}`}
                        >
                          {message.from || 'Unknown Sender'}
                        </p>
                        <span className="text-xs text-gray-500">
                          {formatDistanceToNow(new Date(message.receivedAt), {
                            addSuffix: true,
                            locale: ko,
                          })}
                        </span>
                      </div>
                      <p
                        className={`text-sm truncate ${!message.isRead ? 'text-gray-900 font-medium' : 'text-gray-600'}`}
                      >
                        {message.subject || '(제목 없음)'}
                      </p>
                    </div>
                  </div>
                </div>
              ))
            ) : (
              <div className="p-6 text-center text-gray-500">
                <EnvelopeIcon className="h-12 w-12 mx-auto mb-2 text-gray-300" />
                <p className="text-sm">최근 메일이 없습니다</p>
              </div>
            )}
          </div>
          {recentMessages.length > 0 && (
            <div className="px-6 py-3 border-t border-gray-200">
              <button
                onClick={() => navigate('/mail/inbox')}
                className="text-sm text-blue-600 hover:text-blue-800 font-medium"
              >
                모든 메일 보기 →
              </button>
            </div>
          )}
        </div>

        {/* Quick Actions */}
        <div className="bg-white rounded-lg shadow-sm border border-gray-200">
          <div className="px-6 py-4 border-b border-gray-200">
            <h2 className="text-lg font-semibold text-gray-900">빠른 작업</h2>
          </div>
          <div className="p-6 space-y-3">
            <button
              onClick={() => handleQuickAction('compose')}
              className="w-full flex items-center space-x-3 p-4 bg-blue-50 rounded-lg hover:bg-blue-100 transition-colors group"
            >
              <div className="flex-shrink-0">
                <EnvelopeIcon className="h-5 w-5 text-blue-600 group-hover:text-blue-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="text-sm font-medium text-gray-900">새 메일 작성</p>
                <p className="text-xs text-gray-500">새로운 메일을 작성합니다</p>
              </div>
            </button>

            <button
              onClick={() => handleQuickAction('search')}
              className="w-full flex items-center space-x-3 p-4 bg-green-50 rounded-lg hover:bg-green-100 transition-colors group"
            >
              <div className="flex-shrink-0">
                <MagnifyingGlassIcon className="h-5 w-5 text-green-600 group-hover:text-green-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="text-sm font-medium text-gray-900">메일 검색</p>
                <p className="text-xs text-gray-500">메일을 검색합니다</p>
              </div>
            </button>

            <button
              onClick={() => handleQuickAction('contacts')}
              className="w-full flex items-center space-x-3 p-4 bg-yellow-50 rounded-lg hover:bg-yellow-100 transition-colors group"
            >
              <div className="flex-shrink-0">
                <UserGroupIcon className="h-5 w-5 text-yellow-600 group-hover:text-yellow-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="text-sm font-medium text-gray-900">연락처 관리</p>
                <p className="text-xs text-gray-500">연락처를 관리합니다</p>
              </div>
            </button>

            <button
              onClick={() => navigate('/mailbox/starred')}
              className="w-full flex items-center space-x-3 p-4 bg-purple-50 rounded-lg hover:bg-purple-100 transition-colors group"
            >
              <div className="flex-shrink-0">
                <StarIcon className="h-5 w-5 text-purple-600 group-hover:text-purple-700" />
              </div>
              <div className="flex-1 text-left">
                <p className="text-sm font-medium text-gray-900">중요 메일</p>
                <p className="text-xs text-gray-500">별표 표시된 메일을 봅니다</p>
              </div>
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
