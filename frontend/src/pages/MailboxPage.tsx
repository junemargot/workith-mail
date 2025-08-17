import { format } from 'date-fns'
import { ko } from 'date-fns/locale'
import { Filter } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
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
        return '받은메일함'
      case 'sent':
        return '보낸메일함'
      case 'drafts':
        return '임시보관함'
      case 'trash':
        return '휴지통'
      default:
        return '메일함'
    }
  }, [])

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
      return format(date, 'E', { locale: ko })
    } else {
      return format(date, 'M/d', { locale: ko })
    }
  }, [])

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <LoadingSpinner size="large" />
      </div>
    )
  }

  if (error) {
    return (
      <div className="h-full flex flex-col">
        <div className="bg-white border-b border-gray-200 px-6 py-4">
          <h1 className="text-2xl font-bold text-gray-900">{getMailboxTitle(folder || '')}</h1>
        </div>
        <div className="flex-1 flex items-center justify-center">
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
            <h3 className="mt-4 text-lg font-medium text-gray-900">오류가 발생했습니다</h3>
            <p className="mt-2 text-sm text-gray-500">{error}</p>
            <button
              onClick={() => {
                clearError()
                if (folder) {
                  fetchMessagesByType(folder)
                }
              }}
              className="mt-4 px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700"
            >
              다시 시도
            </button>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="h-full flex flex-col overflow-hidden">
      {/* Advanced Search Modal */}
      <AdvancedSearch
        isOpen={showAdvancedSearch}
        onClose={() => setShowAdvancedSearch(false)}
        onSearch={handleAdvancedSearch}
      />

      {/* Header */}
      <div className="bg-white border-b border-gray-200 px-6 py-4">
        <div className="flex items-center justify-between">
          <h1 className="text-2xl font-bold text-gray-900">{getMailboxTitle(folder || '')}</h1>

          {/* Search Bar */}
          <div className="flex items-center space-x-4">
            <div className="relative">
              <input
                type="text"
                placeholder="메일 검색..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="w-64 pl-10 pr-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
              />
              <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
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
              className="flex items-center px-3 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50"
            >
              <Filter className="w-4 h-4 mr-2" />
              고급 검색
            </button>

            {/* Clear Search */}
            {currentSearchParams && (
              <button onClick={clearSearch} className="text-sm text-blue-600 hover:text-blue-700">
                검색 초기화
              </button>
            )}
          </div>
        </div>

        {/* Toolbar */}
        {selectedMessages.length > 0 && (
          <div className="mt-4 flex items-center space-x-2">
            <span className="text-sm text-gray-600">{selectedMessages.length}개 선택됨</span>
            <div className="flex items-center space-x-2 ml-4">
              <button
                onClick={() => handleBulkAction('read')}
                className="px-3 py-1 text-sm bg-gray-100 hover:bg-gray-200 rounded"
              >
                읽음 처리
              </button>
              <button
                onClick={() => handleBulkAction('star')}
                className="px-3 py-1 text-sm bg-gray-100 hover:bg-gray-200 rounded"
              >
                별표
              </button>
              <button
                onClick={() => handleBulkAction('delete')}
                className="px-3 py-1 text-sm bg-red-100 hover:bg-red-200 text-red-700 rounded"
              >
                삭제
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Message List */}
      <div className="flex-1 bg-white overflow-hidden flex flex-col">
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
        <div className="border-b border-gray-200 px-6 py-3 bg-gray-50">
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
            <span className="ml-4 text-sm font-medium text-gray-700">
              {filteredAndSortedMessages.length === messages.length
                ? `총 ${messages.length}개 메일`
                : `${filteredAndSortedMessages.length}개 표시 (총 ${messages.length}개)`}
            </span>
          </div>
        </div>

        {/* Messages */}
        <div className="flex-1 divide-y divide-gray-200 overflow-y-auto overflow-x-hidden max-w-full">
          {filteredAndSortedMessages.length === 0 ? (
            <div className="text-center py-12">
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
              <h3 className="mt-4 text-sm font-medium text-gray-900">
                {messages.length === 0 ? '메일이 없습니다' : '필터 조건에 맞는 메일이 없습니다'}
              </h3>
              <p className="mt-1 text-sm text-gray-500">
                {messages.length === 0
                  ? '새로운 메일이 도착하면 여기에 표시됩니다.'
                  : '필터 조건을 변경해보세요.'}
              </p>
            </div>
          ) : (
            filteredAndSortedMessages.map((message) => (
              <div
                key={message.id}
                className={`grid grid-cols-[auto_auto_200px_1fr_100px] gap-3 items-center px-6 py-4 hover:bg-gray-50 cursor-pointer transition-colors ${
                  !message.isRead ? 'bg-blue-50 border-l-4 border-blue-500' : ''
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
                      className="w-5 h-5 text-yellow-500"
                      fill="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z" />
                    </svg>
                  ) : (
                    <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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
                    className={`text-sm truncate ${!message.isRead ? 'font-semibold text-gray-900' : 'text-gray-700'}`}
                  >
                    {message.fromName || message.from || message.fromAddress || '알 수 없음'}
                  </p>
                </div>

                {/* Subject & Preview */}
                <div className="overflow-hidden">
                  <div className="flex items-center gap-2">
                    <p
                      className={`text-sm truncate ${!message.isRead ? 'font-semibold text-gray-900' : 'text-gray-900'}`}
                    >
                      {message.subject || '(제목 없음)'}
                    </p>
                    {((message.attachments && message.attachments.length > 0) ||
                      message.hasAttachments) && (
                      <svg
                        className="w-4 h-4 text-gray-400 flex-shrink-0"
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
                  <p className="text-sm text-gray-500 truncate mt-1">
                    {(message.bodyText || message.body || '').replace(/\n/g, ' ').trim()}
                  </p>
                </div>

                {/* Date */}
                <div className="text-sm text-gray-500 text-right">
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
