import { ArrowUpDown, ChevronDown, Filter as FilterIcon } from 'lucide-react'
import React from 'react'
import { useTranslation } from 'react-i18next'

export interface SortOption {
  field: 'receivedAt' | 'subject' | 'from' | 'size'
  direction: 'asc' | 'desc'
}

export interface FilterOption {
  unread?: boolean
  starred?: boolean
  hasAttachment?: boolean
  dateRange?: {
    start?: Date
    end?: Date
  }
}

interface MessageSortFilterProps {
  sortOption: SortOption
  filterOption: FilterOption
  onSortChange: (sort: SortOption) => void
  onFilterChange: (filter: FilterOption) => void
  totalCount: number
  filteredCount?: number
}

export default function MessageSortFilter({
  sortOption,
  filterOption,
  onSortChange,
  onFilterChange,
  totalCount,
  filteredCount,
}: MessageSortFilterProps) {
  const { t } = useTranslation()
  const [showSortMenu, setShowSortMenu] = React.useState(false)
  const [showFilterMenu, setShowFilterMenu] = React.useState(false)

  const sortOptions = [
    { field: 'receivedAt', label: t('mailbox.headers.date') },
    { field: 'subject', label: t('mailbox.headers.subject') },
    { field: 'from', label: t('mailbox.headers.from') },
    { field: 'size', label: t('mailbox.headers.size') },
  ] as const

  const handleSortSelect = (field: SortOption['field']) => {
    if (sortOption.field === field) {
      // 같은 필드 클릭 시 방향 전환
      onSortChange({
        field,
        direction: sortOption.direction === 'asc' ? 'desc' : 'asc',
      })
    } else {
      // 다른 필드 클릭 시
      onSortChange({
        field,
        direction: field === 'receivedAt' ? 'desc' : 'asc',
      })
    }
    setShowSortMenu(false)
  }

  const handleFilterToggle = (key: keyof FilterOption) => {
    onFilterChange({
      ...filterOption,
      [key]: !filterOption[key],
    })
  }

  const activeFilterCount = Object.values(filterOption).filter((v) => v === true).length

  return (
    <div className="flex items-center justify-between border-gray-200 border-b bg-gray-50 px-6 py-3">
      <div className="flex items-center space-x-4">
        {/* Sort Dropdown */}
        <div className="relative">
          <button
            type="button"
            onClick={() => setShowSortMenu(!showSortMenu)}
            className="flex items-center rounded-lg border border-gray-300 bg-white px-3 py-1.5 font-medium text-gray-700 text-sm hover:bg-gray-50"
          >
            <ArrowUpDown className="mr-2 h-4 w-4" />
            {t('mailbox.sort')}: {sortOptions.find((o) => o.field === sortOption.field)?.label}
            {sortOption.direction === 'desc' ? ' ↓' : ' ↑'}
            <ChevronDown className="ml-2 h-4 w-4" />
          </button>

          {showSortMenu && (
            <div className="absolute left-0 z-10 mt-2 w-48 rounded-lg border border-gray-200 bg-white shadow-lg">
              {sortOptions.map((option) => (
                <button
                  type="button"
                  key={option.field}
                  onClick={() => handleSortSelect(option.field)}
                  className={`w-full px-4 py-2 text-left text-sm hover:bg-gray-50 ${
                    sortOption.field === option.field
                      ? 'bg-blue-50 font-medium text-blue-600'
                      : 'text-gray-700'
                  }`}
                >
                  <div className="flex items-center justify-between">
                    <span>{option.label}</span>
                    {sortOption.field === option.field && (
                      <span className="text-xs">
                        {sortOption.direction === 'desc' ? t('mailbox.descending') : t('mailbox.ascending')}
                      </span>
                    )}
                  </div>
                </button>
              ))}
            </div>
          )}
        </div>

        {/* Filter Dropdown */}
        <div className="relative">
          <button
            type="button"
            onClick={() => setShowFilterMenu(!showFilterMenu)}
            className="flex items-center rounded-lg border border-gray-300 bg-white px-3 py-1.5 font-medium text-gray-700 text-sm hover:bg-gray-50"
          >
            <FilterIcon className="mr-2 h-4 w-4" />
            {t('mailbox.filter')}
            {activeFilterCount > 0 && (
              <span className="ml-2 rounded-full bg-blue-600 px-1.5 py-0.5 font-semibold text-white text-xs">
                {activeFilterCount}
              </span>
            )}
            <ChevronDown className="ml-2 h-4 w-4" />
          </button>

          {showFilterMenu && (
            <div className="absolute left-0 z-10 mt-2 w-56 rounded-lg border border-gray-200 bg-white p-4 shadow-lg">
              <div className="space-y-3">
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={filterOption.unread || false}
                    onChange={() => handleFilterToggle('unread')}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-gray-700 text-sm">{t('mailbox.filters.unreadOnly')}</span>
                </label>

                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={filterOption.starred || false}
                    onChange={() => handleFilterToggle('starred')}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-gray-700 text-sm">{t('mailbox.filters.starredOnly')}</span>
                </label>

                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={filterOption.hasAttachment || false}
                    onChange={() => handleFilterToggle('hasAttachment')}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-gray-700 text-sm">{t('mailbox.filters.withAttachment')}</span>
                </label>
              </div>

              {activeFilterCount > 0 && (
                <button
                  type="button"
                  onClick={() => onFilterChange({})}
                  className="mt-3 w-full text-center text-blue-600 text-sm hover:text-blue-700"
                >
                  {t('mailbox.clearFilter')}
                </button>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Count Display */}
      <div className="text-gray-600 text-sm">
        {filteredCount !== undefined && filteredCount !== totalCount ? (
          <>
            <span className="font-medium">{filteredCount}</span>
            <span className="text-gray-400"> / </span>
            <span>{totalCount}</span>
            <span className="text-gray-400"> {t('mailbox.emailCount')}</span>
          </>
        ) : (
          <>
            <span className="font-medium">{totalCount}</span>
            <span className="text-gray-400"> {t('mailbox.emailCount')}</span>
          </>
        )}
      </div>
    </div>
  )
}
