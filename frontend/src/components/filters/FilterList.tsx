import {
  ChevronDown,
  ChevronUp,
  Copy,
  Download,
  Edit,
  GripVertical,
  Pause,
  Play,
  Power,
  Trash2,
} from 'lucide-react'
import type React from 'react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { FilterSummary } from '../../types/filter'

interface FilterListProps {
  filters: FilterSummary[]
  selectedFilters: string[]
  onSelectionChange: (selectedIds: string[]) => void
  onEdit: (filterId: string) => void
  onDelete: (filterId: string) => void
  onToggle: (filterId: string) => void
  onCopy: (filterId: string) => void
  onExport: (filterId: string) => void
  onPriorityUpdate: (filterId: string, newPriority: number) => void
}

const FilterList: React.FC<FilterListProps> = ({
  filters,
  selectedFilters,
  onSelectionChange,
  onEdit,
  onDelete,
  onToggle,
  onCopy,
  onExport,
  onPriorityUpdate,
}) => {
  const { t } = useTranslation()
  const [draggedFilter, setDraggedFilter] = useState<string | null>(null)
  const [dropTarget, setDropTarget] = useState<string | null>(null)

  const handleSelectAll = (checked: boolean) => {
    if (checked) {
      onSelectionChange(filters.map((f) => f.id))
    } else {
      onSelectionChange([])
    }
  }

  const handleSelectFilter = (filterId: string, checked: boolean) => {
    if (checked) {
      onSelectionChange([...selectedFilters, filterId])
    } else {
      onSelectionChange(selectedFilters.filter((id) => id !== filterId))
    }
  }

  const handleDragStart = (e: React.DragEvent, filterId: string) => {
    setDraggedFilter(filterId)
    e.dataTransfer.effectAllowed = 'move'
  }

  const handleDragOver = (e: React.DragEvent, filterId: string) => {
    e.preventDefault()
    e.dataTransfer.dropEffect = 'move'
    if (draggedFilter && draggedFilter !== filterId) {
      setDropTarget(filterId)
    }
  }

  const handleDrop = (e: React.DragEvent, targetFilterId: string) => {
    e.preventDefault()

    if (!draggedFilter || draggedFilter === targetFilterId) {
      setDraggedFilter(null)
      setDropTarget(null)
      return
    }

    const draggedFilterObj = filters.find((f) => f.id === draggedFilter)
    const targetFilterObj = filters.find((f) => f.id === targetFilterId)

    if (draggedFilterObj && targetFilterObj) {
      // 우선순위 업데이트
      onPriorityUpdate(draggedFilter, targetFilterObj.priority)
    }

    setDraggedFilter(null)
    setDropTarget(null)
  }

  const handlePriorityChange = (filterId: string, direction: 'up' | 'down') => {
    const filterIndex = filters.findIndex((f) => f.id === filterId)
    if (filterIndex === -1) return

    let newPriority: number
    if (direction === 'up' && filterIndex > 0) {
      newPriority = filters[filterIndex - 1].priority
    } else if (direction === 'down' && filterIndex < filters.length - 1) {
      newPriority = filters[filterIndex + 1].priority
    } else {
      return
    }

    onPriorityUpdate(filterId, newPriority)
  }

  const formatLastExecuted = (dateString?: string) => {
    if (!dateString) return t('filtersPage.filterList.neverExecuted')

    const date = new Date(dateString)
    const now = new Date()
    const diffMs = now.getTime() - date.getTime()
    const diffHours = Math.floor(diffMs / (1000 * 60 * 60))
    const diffDays = Math.floor(diffHours / 24)

    if (diffDays > 7) {
      return date.toLocaleDateString()
    } else if (diffDays > 0) {
      return t('filtersPage.filterList.daysAgo', { count: diffDays })
    } else if (diffHours > 0) {
      return t('filtersPage.filterList.hoursAgo', { count: diffHours })
    } else {
      return t('filtersPage.filterList.justNow')
    }
  }

  if (filters.length === 0) {
    return (
      <div className="py-12 text-center">
        <Power className="mx-auto h-12 w-12 text-gray-400" />
        <h3 className="mt-2 font-medium text-gray-900 text-sm">{t('filtersPage.filterList.noFilters')}</h3>
        <p className="mt-1 text-gray-500 text-sm">{t('filtersPage.filterList.createFilterToClassify')}</p>
      </div>
    )
  }

  const allSelected = filters.length > 0 && selectedFilters.length === filters.length
  const someSelected = selectedFilters.length > 0 && selectedFilters.length < filters.length

  return (
    <div className="rounded-lg bg-white shadow">
      {/* 헤더 */}
      <div className="border-gray-200 border-b px-4 py-3 sm:px-6">
        <div className="flex items-center justify-between">
          <div className="flex items-center">
            <input
              type="checkbox"
              checked={allSelected}
              ref={(input) => {
                if (input) input.indeterminate = someSelected
              }}
              onChange={(e) => handleSelectAll(e.target.checked)}
              className="h-4 w-4 rounded border-gray-300 text-blue-600 focus:ring-blue-500"
            />
            <span className="ml-3 font-medium text-gray-900 text-sm">
              {t('filtersPage.filterList.filterList')} ({filters.length}개)
            </span>
          </div>
          <div className="text-gray-500 text-sm">{t('filtersPage.filterList.sortedByPriority')}</div>
        </div>
      </div>

      {/* 필터 목록 */}
      <div className="divide-y divide-gray-200">
        {filters.map((filter, index) => (
          <div
            key={filter.id}
            draggable
            onDragStart={(e) => handleDragStart(e, filter.id)}
            onDragOver={(e) => handleDragOver(e, filter.id)}
            onDrop={(e) => handleDrop(e, filter.id)}
            className={`relative px-4 py-4 transition-colors hover:bg-gray-50 sm:px-6 ${draggedFilter === filter.id ? 'opacity-50' : ''}
              ${dropTarget === filter.id ? 'border-blue-200 bg-blue-50' : ''}
            `}
          >
            <div className="flex items-center justify-between">
              {/* 왼쪽: 체크박스, 드래그 핸들, 필터 정보 */}
              <div className="flex min-w-0 flex-1 items-center space-x-3">
                <input
                  type="checkbox"
                  checked={selectedFilters.includes(filter.id)}
                  onChange={(e) => handleSelectFilter(filter.id, e.target.checked)}
                  className="h-4 w-4 rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                />

                <GripVertical className="h-4 w-4 cursor-move text-gray-400" />

                <div className="min-w-0 flex-1">
                  <div className="flex items-center space-x-2">
                    {/* 필터 상태 표시 */}
                    <div
                      className={`flex items-center space-x-1 rounded-full px-2 py-1 font-medium text-xs ${
                        filter.isActive
                          ? 'bg-green-100 text-green-800'
                          : 'bg-gray-100 text-gray-800'
                      }
                    `}
                    >
                      {filter.isActive ? (
                        <Play className="h-3 w-3" />
                      ) : (
                        <Pause className="h-3 w-3" />
                      )}
                      <span>{filter.isActive ? t('filtersPage.filterList.active') : t('filtersPage.filterList.inactive')}</span>
                    </div>

                    {/* 우선순위 */}
                    <span className="rounded bg-gray-100 px-2 py-1 text-gray-500 text-xs">
                      #{filter.priority}
                    </span>

                    {/* 필터명 */}
                    <h3 className="truncate font-medium text-gray-900 text-sm">{filter.name}</h3>
                  </div>

                  {/* 설명 */}
                  {filter.description && (
                    <p className="mt-1 truncate text-gray-500 text-sm">{filter.description}</p>
                  )}

                  {/* 조건 및 액션 개수, 통계 */}
                  <div className="mt-2 flex items-center space-x-4 text-gray-500 text-xs">
                    <span>{t('filtersPage.filterList.conditions', { count: filter.conditionCount })}</span>
                    <span>{t('filtersPage.filterList.actions', { count: filter.actionCount })}</span>
                    {filter.stats && (
                      <>
                        <span>{t('filtersPage.filterList.executions', { count: filter.stats.executionCount })}</span>
                        <span>{t('filtersPage.filterList.lastExecuted', { date: formatLastExecuted(filter.stats.lastExecuted) })}</span>
                      </>
                    )}
                  </div>
                </div>
              </div>

              {/* 오른쪽: 우선순위 버튼, 액션 메뉴 */}
              <div className="flex items-center space-x-2">
                {/* 우선순위 조정 버튼 */}
                <div className="flex flex-col">
                  <button
                    onClick={() => handlePriorityChange(filter.id, 'up')}
                    disabled={index === 0}
                    className="p-1 text-gray-400 hover:text-gray-600 disabled:cursor-not-allowed disabled:opacity-30"
                  >
                    <ChevronUp className="h-4 w-4" />
                  </button>
                  <button
                    onClick={() => handlePriorityChange(filter.id, 'down')}
                    disabled={index === filters.length - 1}
                    className="p-1 text-gray-400 hover:text-gray-600 disabled:cursor-not-allowed disabled:opacity-30"
                  >
                    <ChevronDown className="h-4 w-4" />
                  </button>
                </div>

                {/* 액션 버튼들 */}
                <div className="flex items-center space-x-1">
                  <button
                    onClick={() => onToggle(filter.id)}
                    className="p-2 text-gray-400 hover:text-gray-600"
                    title={filter.isActive ? t('filtersPage.filterList.toggleFilter', { action: t('filtersPage.filterList.toggleInactive') }) : t('filtersPage.filterList.toggleFilter', { action: t('filtersPage.filterList.toggleActive') })}
                  >
                    <Power className="h-4 w-4" />
                  </button>

                  <button
                    onClick={() => onEdit(filter.id)}
                    className="p-2 text-gray-400 hover:text-blue-600"
                    title={t('filtersPage.filterList.editFilter')}
                  >
                    <Edit className="h-4 w-4" />
                  </button>

                  <button
                    onClick={() => onCopy(filter.id)}
                    className="p-2 text-gray-400 hover:text-green-600"
                    title={t('filtersPage.filterList.copyFilter')}
                  >
                    <Copy className="h-4 w-4" />
                  </button>

                  <button
                    onClick={() => onExport(filter.id)}
                    className="p-2 text-gray-400 hover:text-yellow-600"
                    title={t('filtersPage.filterList.exportFilter')}
                  >
                    <Download className="h-4 w-4" />
                  </button>

                  <button
                    onClick={() => onDelete(filter.id)}
                    className="p-2 text-gray-400 hover:text-red-600"
                    title={t('filtersPage.filterList.deleteFilter')}
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  )
}

export default FilterList
