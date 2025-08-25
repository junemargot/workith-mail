import { format } from 'date-fns'
import { ko } from 'date-fns/locale'
import { Filter } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { useMailTranslation, useUiTranslation } from '../hooks/useTranslation'
import MessageSortFilter, {
  type FilterOption,
  type SortOption,
} from '../components/mail/MessageSortFilter'
import AdvancedSearch, { type SearchParams } from '../components/search/AdvancedSearch'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import Pagination from '../components/ui/Pagination'
import { type Message, useMailStore } from '../stores/mailStore'

interface MailboxPageParams extends Record<string, string | undefined> {
  folder: string
}

type BulkAction = 'read' | 'unread' | 'star' | 'delete'

export default function MailboxPage() {
  const { folder } = useParams<MailboxPageParams>()
  const navigate = useNavigate()
  const { t: tMail } = useMailTranslation()
  const { t: tUi } = useUiTranslation()
  const {
    messages,
    isLoading,
    pagination,
    fetchMessagesByType,
    markAsRead,
    markAsUnread,
    toggleStar,
    deleteMessage,
    error,
    clearError,
  } = useMailStore()

  const [selectedMessages, setSelectedMessages] = useState<string[]>([])
  const [searchQuery, setSearchQuery] = useState('')
  const [showAdvancedSearch, setShowAdvancedSearch] = useState(false)
  const [currentSearchParams, setCurrentSearchParams] = useState<SearchParams | null>(null)
  const [sortOption, setSortOption] = useState<SortOption>({
    field: 'receivedAt',
    direction: 'desc',
  })
  const [filterOption, setFilterOption] = useState<FilterOption>({})

  useEffect(() => {
    if (folder) {
      // 이전 에러 상태 클리어
      clearError()

      // 폴더 타입에 해당하는 mailbox UUID를 찾아서 메시지 가져오기
      fetchMessagesByType(folder)
    }
  }, [folder, fetchMessagesByType, clearError])

  const getMailboxTitle = useCallback((folder: string): string => {
    switch (folder) {
      case 'inbox':
        return tMail('inbox')
      case 'sent':
        return tMail('sent')
      case 'drafts':
        return tMail('drafts')
      case 'trash':
        return tMail('trash')
      default:
        return tMail('title')
    }
  }, [tMail])

  const handleMessageSelect = useCallback((messageId: string): void => {
    setSelectedMessages((prev) =>
      prev.includes(messageId) ? prev.filter((id) => id !== messageId) : [...prev, messageId]
    )
  }, [])

  const handleSelectAll = useCallback((): void => {
    // filteredAndSortedMessages는 아래에서 정의되므로 messages를 직접 사용
    const filtered = messages.filter((m) => {
      if (filterOption.unread && m.isRead) return false
      if (filterOption.starred && !m.isStarred) return false
      if (filterOption.hasAttachment && (!m.attachments || m.attachments.length === 0)) return false
      return true
    })

    setSelectedMessages(
      selectedMessages.length === filtered.length ? [] : filtered.map((m) => m.id)
    )
  }, [selectedMessages.length, messages, filterOption])

  const handleMessageClick = useCallback(
    (message: Message): void => {
      if (!message.isRead) {
        markAsRead(message.id)
      }
      // 메일 상세 페이지로 이동 또는 모달 열기
      navigate(`/message/${message.id}`)
    },
    [markAsRead, navigate]
  )

  const handleBulkAction = useCallback(
    async (action: BulkAction): Promise<void> => {
      for (const messageId of selectedMessages) {
        switch (action) {
          case 'read':
            await markAsRead(messageId)
            break
          case 'unread':
            await markAsUnread(messageId)
            break
          case 'star':
            await toggleStar(messageId)
            break
          case 'delete':
            await deleteMessage(messageId)
            break
        }
      }
      setSelectedMessages([])
    },
    [selectedMessages, markAsRead, markAsUnread, toggleStar, deleteMessage]
  )

  const handleAdvancedSearch = useCallback(async (params: SearchParams): Promise<void> => {
    setCurrentSearchParams(params)
    setShowAdvancedSearch(false)

    // TODO: API 호출로 검색 수행
    console.log('Advanced search params:', params)
    // searchMessages API 호출 필요
  }, [])

  const clearSearch = useCallback((): void => {
    setSearchQuery('')
    setCurrentSearchParams(null)
    if (folder) {
      fetchMessagesByType(folder)
    }
  }, [folder, fetchMessagesByType])

  // 필터링과 정렬 적용
  const filteredAndSortedMessages = useMemo(() => {
    let filtered = [...messages]

    // 필터링 적용
    if (filterOption.unread) {
      filtered = filtered.filter((m) => !m.isRead)
    }
    if (filterOption.starred) {
      filtered = filtered.filter((m) => m.isStarred)
    }
    if (filterOption.hasAttachment) {
      filtered = filtered.filter((m) => m.attachments && m.attachments.length > 0)
    }

    // 정렬 적용
    filtered.sort((a, b) => {
      let compareValue = 0

      switch (sortOption.field) {
        case 'receivedAt':
          compareValue = new Date(a.receivedAt).getTime() - new Date(b.receivedAt).getTime()
          break
        case 'subject':
          compareValue = a.subject.localeCompare(b.subject, 'ko')
          break
        case 'from':
          compareValue = a.from.localeCompare(b.from, 'ko')
          break
        case 'size': {
          // size 필드가 없으면 본문 길이로 대체
          const sizeA = a.size || a.body.length
          const sizeB = b.size || b.body.length
          compareValue = sizeA - sizeB
          break
        }
      }

      return sortOption.direction === 'asc' ? compareValue : -compareValue
    })

    return filtered
  }, [messages, sortOption, filterOption])

  const formatMessageDate = useCallback((dateString: string): string => {
    const date = new Date(dateString)
    const now = new Date()
    const diffInDays = Math.floor((now.getTime() - date.getTime()) / (1000 * 60 * 60 * 24))

    if (diffInDays === 0) {
      return format(date, 'HH:mm', { locale: ko })
    } else if (diffInDays < 7) {
      // 요일을 i18n을 사용하여 표시
      const dayOfWeek = format(date, 'E', { locale: ko })
      const weekdayMap: Record<string, string> = {
        '월': tUi('date.weekdays.mon'),
        '화': tUi('date.weekdays.tue'),
        '수': tUi('date.weekdays.wed'),
        '목': tUi('date.weekdays.thu'),
        '금': tUi('date.weekdays.fri'),
        '토': tUi('date.weekdays.sat'),
        '일': tUi('date.weekdays.sun'),
      }
      return weekdayMap[dayOfWeek] || dayOfWeek
    } else {
      return format(date, 'M/d', { locale: ko })
    }
  }, [tMail, tUi])

  if (isLoading) {
    return (
      <div className="flex h-64 items-center justify-center">
        <LoadingSpinner size="large" />
      </div>
    )
  }

  if (error) {
    return (
      <div className="flex h-full flex-col">
        <div className="border-gray-200 border-b bg-white px-6 py-4">
          <h1 className="font-bold text-2xl text-gray-900">{getMailboxTitle(folder || '')}</h1>
        </div>
        <div className="flex flex-1 items-center justify-center">
          <div className="text-center">
            <svg
              className="mx-auto h-12 w-12 text-red-400"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-2.5L13.732 4c-.77-.833-1.964-.833-2.732 0L3.732 16.5c-.77.833.192 2.5 1.732 2.5z"
              />
            </svg>
            <h3 className="mt-4 font-medium text-gray-900 text-lg">{tMail('error.title')}</h3>
            <p className="mt-2 text-gray-500 text-sm">{error}</p>
            <button
              onClick={() => {
                clearError()
                if (folder) {
                  fetchMessagesByType(folder)
                }
              }}
              className="mt-4 rounded-lg bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
            >
              {tMail('actions.retry')}
            </button>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="flex h-full flex-col overflow-hidden">
      {/* Advanced Search Modal */}
      <AdvancedSearch
        isOpen={showAdvancedSearch}
        onClose={() => setShowAdvancedSearch(false)}
        onSearch={handleAdvancedSearch}
      />

      {/* Header */}
      <div className="border-gray-200 border-b bg-white px-6 py-4">
        <div className="flex items-center justify-between">
          <h1 className="font-bold text-2xl text-gray-900">{getMailboxTitle(folder || '')}</h1>

          {/* Search Bar */}
          <div className="flex items-center space-x-4">
            <div className="relative">
              <input
                type="text"
                placeholder={tMail('search')}
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="w-64 rounded-lg border border-gray-300 py-2 pr-4 pl-10 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
              />
              <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3">
                <svg
                  className="h-5 w-5 text-gray-400"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                >
                  <path
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    strokeWidth={2}
                    d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"
                  />
                </svg>
              </div>
            </div>

            {/* Advanced Search Button */}
            <button
              onClick={() => setShowAdvancedSearch(true)}
              className="flex items-center rounded-lg border border-gray-300 bg-white px-3 py-2 font-medium text-gray-700 text-sm hover:bg-gray-50"
            >
              <Filter className="mr-2 h-4 w-4" />
              {tMail('advancedSearch')}
            </button>

            {/* Clear Search */}
            {currentSearchParams && (
              <button onClick={clearSearch} className="text-blue-600 text-sm hover:text-blue-700">
                {tMail('clearSearch')}
              </button>
            )}
          </div>
        </div>

        {/* Toolbar */}
        {selectedMessages.length > 0 && (
          <div className="mt-4 flex items-center space-x-2">
            <span className="text-gray-600 text-sm">{tMail('selected', { count: selectedMessages.length })}</span>
            <div className="ml-4 flex items-center space-x-2">
              <button
                onClick={() => handleBulkAction('read')}
                className="rounded bg-gray-100 px-3 py-1 text-sm hover:bg-gray-200"
              >
                {tMail('actions.markAsRead')}
              </button>
              <button
                onClick={() => handleBulkAction('star')}
                className="rounded bg-gray-100 px-3 py-1 text-sm hover:bg-gray-200"
              >
                {tMail('actions.star')}
              </button>
              <button
                onClick={() => handleBulkAction('delete')}
                className="rounded bg-red-100 px-3 py-1 text-red-700 text-sm hover:bg-red-200"
              >
                {tMail('actions.delete')}
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Message List */}
      <div className="flex flex-1 flex-col overflow-hidden bg-white">
        {/* Sort and Filter Bar */}
        <MessageSortFilter
          sortOption={sortOption}
          filterOption={filterOption}
          onSortChange={setSortOption}
          onFilterChange={setFilterOption}
          totalCount={messages.length}
          filteredCount={filteredAndSortedMessages.length}
        />

        {/* List Header */}
        <div className="border-gray-200 border-b bg-gray-50 px-6 py-3">
          <div className="flex items-center">
            <label className="flex items-center">
              <input
                type="checkbox"
                checked={
                  selectedMessages.length === filteredAndSortedMessages.length &&
                  filteredAndSortedMessages.length > 0
                }
                onChange={handleSelectAll}
                className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
              />
            </label>
            <span className="ml-4 font-medium text-gray-700 text-sm">
              {filteredAndSortedMessages.length === messages.length
                ? tMail('totalCount', { count: messages.length })
                : tMail('filteredCount', { filtered: filteredAndSortedMessages.length, total: messages.length })}
            </span>
          </div>
        </div>

        {/* Messages */}
        <div className="max-w-full flex-1 divide-y divide-gray-200 overflow-y-auto overflow-x-hidden">
          {filteredAndSortedMessages.length === 0 ? (
            <div className="py-12 text-center">
              <svg
                className="mx-auto h-12 w-12 text-gray-400"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth={2}
                  d="M20 13V6a2 2 0 00-2-2H6a2 2 0 00-2 2v7m16 0v5a2 2 0 01-2 2H6a2 2 0 01-2 2v-5m16 0h-2M4 13h2"
                />
              </svg>
              <h3 className="mt-4 font-medium text-gray-900 text-sm">
                {messages.length === 0 ? tMail('empty.title') : tMail('empty.noFiltered')}
              </h3>
              <p className="mt-1 text-gray-500 text-sm">
                {messages.length === 0
                  ? tMail('empty.description')
                  : tMail('empty.changeFilter')}
              </p>
            </div>
          ) : (
            filteredAndSortedMessages.map((message) => (
              <div
                key={message.id}
                className={`grid cursor-pointer grid-cols-[auto_auto_200px_1fr_100px] items-center gap-3 px-6 py-4 transition-colors hover:bg-gray-50 ${
                  !message.isRead ? 'border-blue-500 border-l-4 bg-blue-50' : ''
                }`}
                onClick={() => handleMessageClick(message)}
              >
                {/* Checkbox */}
                <label className="flex items-center" onClick={(e) => e.stopPropagation()}>
                  <input
                    type="checkbox"
                    checked={selectedMessages.includes(message.id)}
                    onChange={() => handleMessageSelect(message.id)}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                </label>

                {/* Star */}
                <button
                  onClick={(e) => {
                    e.stopPropagation()
                    toggleStar(message.id)
                  }}
                  className="text-gray-400 hover:text-yellow-500"
                >
                  {message.isStarred ? (
                    <svg
                      className="h-5 w-5 text-yellow-500"
                      fill="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z" />
                    </svg>
                  ) : (
                    <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path
                        strokeLinecap="round"
                        strokeLinejoin="round"
                        strokeWidth={2}
                        d="M11.049 2.927c.3-.921 1.603-.921 1.902 0l1.519 4.674a1 1 0 00.95.69h4.915c.969 0 1.371 1.24.588 1.81l-3.976 2.888a1 1 0 00-.363 1.118l1.518 4.674c.3.922-.755 1.688-1.538 1.118l-3.976-2.888a1 1 0 00-1.176 0l-3.976 2.888c-.783.57-1.838-.197-1.538-1.118l1.518-4.674a1 1 0 00-.363-1.118l-3.976-2.888c-.784-.57-.38-1.81.588-1.81h4.914a1 1 0 00.951-.69l1.519-4.674z"
                      />
                    </svg>
                  )}
                </button>

                {/* Sender */}
                <div className="overflow-hidden">
                  <p
                    className={`truncate text-sm ${!message.isRead ? 'font-semibold text-gray-900' : 'text-gray-700'}`}
                  >
                    {message.fromName || message.from || message.fromAddress || tMail('unknownSender')}
                  </p>
                </div>

                {/* Subject & Preview */}
                <div className="overflow-hidden">
                  <div className="flex items-center gap-2">
                    <p
                      className={`truncate text-sm ${!message.isRead ? 'font-semibold text-gray-900' : 'text-gray-900'}`}
                    >
                      {message.subject || tMail('noSubject')}
                    </p>
                    {((message.attachments && message.attachments.length > 0) ||
                      message.hasAttachments) && (
                      <svg
                        className="h-4 w-4 flex-shrink-0 text-gray-400"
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
                    )}
                  </div>
                  <p className="mt-1 truncate text-gray-500 text-sm">
                    {(message.bodyText || message.body || '').replace(/\n/g, ' ').trim()}
                  </p>
                </div>

                {/* Date */}
                <div className="text-right text-gray-500 text-sm">
                  {formatMessageDate(message.receivedAt || message.sentAt || '')}
                </div>
              </div>
            ))
          )}
        </div>

        {/* Pagination */}
        {filteredAndSortedMessages.length > 0 && (
          <Pagination
            currentPage={pagination.currentPage}
            totalPages={pagination.totalPages}
            totalItems={filteredAndSortedMessages.length}
            itemsPerPage={pagination.itemsPerPage}
            onPageChange={(page) => {
              // TODO: 페이지 변경 처리
              console.log('Page changed to:', page)
            }}
            onItemsPerPageChange={(size) => {
              // TODO: 페이지 크기 변경 처리
              console.log('Items per page changed to:', size)
            }}
          />
        )}
      </div>
    </div>
  )
}
