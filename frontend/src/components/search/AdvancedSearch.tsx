import { Calendar, Search, X } from 'lucide-react'
import { useState } from 'react'
import { useMailTranslation } from '../../hooks/useTranslation'

interface AdvancedSearchProps {
  onSearch: (params: SearchParams) => void
  onClose: () => void
  isOpen: boolean
}

export interface SearchParams {
  keyword: string
  startDate?: string
  endDate?: string
  from?: string
  to?: string
  hasAttachment?: boolean
  isUnread?: boolean
  isStarred?: boolean
  mailboxType?: string
}

export default function AdvancedSearch({ onSearch, onClose, isOpen }: AdvancedSearchProps) {
  const { t: tMail } = useMailTranslation()
  const [searchParams, setSearchParams] = useState<SearchParams>({
    keyword: '',
  })

  const [dateRange, setDateRange] = useState({
    startDate: '',
    endDate: '',
  })

  const handleSearch = () => {
    const params: SearchParams = {
      ...searchParams,
      startDate: dateRange.startDate || undefined,
      endDate: dateRange.endDate || undefined,
    }
    onSearch(params)
  }

  const handleReset = () => {
    setSearchParams({ keyword: '' })
    setDateRange({ startDate: '', endDate: '' })
  }

  if (!isOpen) return null

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      <div className="flex min-h-screen items-center justify-center px-4">
        {/* Backdrop */}
        <div
          className="fixed inset-0 bg-black bg-opacity-30 transition-opacity"
          onClick={onClose}
        ></div>

        {/* Modal */}
        <div className="relative w-full max-w-2xl rounded-lg bg-white p-6 shadow-xl">
          {/* Header */}
          <div className="mb-6 flex items-center justify-between">
            <h2 className="font-semibold text-gray-900 text-xl">{tMail('advancedSearchModal.title')}</h2>
            <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
              <X className="h-5 w-5" />
            </button>
          </div>

          {/* Search Form */}
          <div className="space-y-4">
            {/* Keyword Search */}
            <div>
              <label className="mb-1 block font-medium text-gray-700 text-sm">{tMail('advancedSearchModal.keyword')}</label>
              <div className="relative">
                <input
                  type="text"
                  value={searchParams.keyword}
                  onChange={(e) => setSearchParams({ ...searchParams, keyword: e.target.value })}
                  placeholder={tMail('advancedSearchModal.keywordPlaceholder')}
                  className="w-full rounded-lg border border-gray-300 py-2 pr-3 pl-10 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                />
                <Search className="absolute top-2.5 left-3 h-5 w-5 text-gray-400" />
              </div>
            </div>

            {/* Date Range */}
            <div className="grid grid-cols-2 gap-4">
              <div>
                <label className="mb-1 block font-medium text-gray-700 text-sm">{tMail('advancedSearchModal.startDate')}</label>
                <div className="relative">
                  <input
                    type="date"
                    value={dateRange.startDate}
                    onChange={(e) => setDateRange({ ...dateRange, startDate: e.target.value })}
                    className="w-full rounded-lg border border-gray-300 py-2 pr-3 pl-10 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                  />
                  <Calendar className="absolute top-2.5 left-3 h-5 w-5 text-gray-400" />
                </div>
              </div>
              <div>
                <label className="mb-1 block font-medium text-gray-700 text-sm">{tMail('advancedSearchModal.endDate')}</label>
                <div className="relative">
                  <input
                    type="date"
                    value={dateRange.endDate}
                    onChange={(e) => setDateRange({ ...dateRange, endDate: e.target.value })}
                    className="w-full rounded-lg border border-gray-300 py-2 pr-3 pl-10 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                  />
                  <Calendar className="absolute top-2.5 left-3 h-5 w-5 text-gray-400" />
                </div>
              </div>
            </div>

            {/* From/To Fields */}
            <div className="grid grid-cols-2 gap-4">
              <div>
                <label className="mb-1 block font-medium text-gray-700 text-sm">{tMail('advancedSearchModal.from')}</label>
                <input
                  type="text"
                  value={searchParams.from || ''}
                  onChange={(e) => setSearchParams({ ...searchParams, from: e.target.value })}
                  placeholder={tMail('advancedSearchModal.fromPlaceholder')}
                  className="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                />
              </div>
              <div>
                <label className="mb-1 block font-medium text-gray-700 text-sm">{tMail('advancedSearchModal.to')}</label>
                <input
                  type="text"
                  value={searchParams.to || ''}
                  onChange={(e) => setSearchParams({ ...searchParams, to: e.target.value })}
                  placeholder={tMail('advancedSearchModal.toPlaceholder')}
                  className="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
                />
              </div>
            </div>

            {/* Filters */}
            <div>
              <label className="mb-2 block font-medium text-gray-700 text-sm">{tMail('advancedSearchModal.filterOptions')}</label>
              <div className="space-y-2">
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={searchParams.hasAttachment || false}
                    onChange={(e) =>
                      setSearchParams({ ...searchParams, hasAttachment: e.target.checked })
                    }
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-gray-700 text-sm">{tMail('advancedSearchModal.hasAttachment')}</span>
                </label>
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={searchParams.isUnread || false}
                    onChange={(e) =>
                      setSearchParams({ ...searchParams, isUnread: e.target.checked })
                    }
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-gray-700 text-sm">{tMail('advancedSearchModal.isUnread')}</span>
                </label>
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={searchParams.isStarred || false}
                    onChange={(e) =>
                      setSearchParams({ ...searchParams, isStarred: e.target.checked })
                    }
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-gray-700 text-sm">{tMail('advancedSearchModal.isStarred')}</span>
                </label>
              </div>
            </div>

            {/* Mailbox Type */}
            <div>
              <label className="mb-1 block font-medium text-gray-700 text-sm">{tMail('advancedSearchModal.mailbox')}</label>
              <select
                value={searchParams.mailboxType || ''}
                onChange={(e) => setSearchParams({ ...searchParams, mailboxType: e.target.value })}
                className="w-full rounded-lg border border-gray-300 px-3 py-2 focus:border-blue-500 focus:ring-2 focus:ring-blue-500"
              >
                <option value="">{tMail('advancedSearchModal.allMailboxes')}</option>
                <option value="INBOX">{tMail('advancedSearchModal.inbox')}</option>
                <option value="SENT">{tMail('advancedSearchModal.sent')}</option>
                <option value="DRAFTS">{tMail('advancedSearchModal.drafts')}</option>
                <option value="TRASH">{tMail('advancedSearchModal.trash')}</option>
              </select>
            </div>
          </div>

          {/* Actions */}
          <div className="mt-6 flex justify-end space-x-3">
            <button
              onClick={handleReset}
              className="rounded-lg bg-gray-100 px-4 py-2 font-medium text-gray-700 text-sm transition-colors hover:bg-gray-200"
            >
              {tMail('advancedSearchModal.reset')}
            </button>
            <button
              onClick={handleSearch}
              className="rounded-lg bg-blue-600 px-4 py-2 font-medium text-sm text-white transition-colors hover:bg-blue-700"
            >
              {tMail('advancedSearchModal.search')}
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
