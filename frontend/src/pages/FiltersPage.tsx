import { BarChart3, Plus, Upload } from 'lucide-react'
import type React from 'react'
import { useCallback, useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import FilterForm from '../components/filters/FilterForm'
import FilterList from '../components/filters/FilterList'
import FilterStats from '../components/filters/FilterStats'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import { filterApi } from '../services/filterApi'
import type { FilterMetadata, FilterStatistics, FilterSummary } from '../types/filter'

const FiltersPage: React.FC = () => {
  const { t } = useTranslation()
  const [filters, setFilters] = useState<FilterSummary[]>([])
  const [statistics, setStatistics] = useState<FilterStatistics | null>(null)
  const [metadata, setMetadata] = useState<FilterMetadata | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  // UI 상태
  const [showForm, setShowForm] = useState(false)
  const [showStats, setShowStats] = useState(false)
  const [editingFilter, setEditingFilter] = useState<string | null>(null)
  const [selectedFilters, setSelectedFilters] = useState<string[]>([])

  const loadData = useCallback(async () => {
    try {
      setLoading(true)
      const [filtersData, statsData, metadataData] = await Promise.all([
        filterApi.getUserFilters(),
        filterApi.getFilterStatistics(),
        filterApi.getFilterMetadata(),
      ])

      setFilters(filtersData)
      setStatistics(statsData)
      setMetadata(metadataData)
      setError(null)
    } catch (err) {
      setError(err instanceof Error ? err.message : t('filtersPage.error'))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    loadData()
  }, [loadData])

  const handleCreateFilter = () => {
    setEditingFilter(null)
    setShowForm(true)
  }

  const handleEditFilter = (filterId: string) => {
    setEditingFilter(filterId)
    setShowForm(true)
  }

  const handleFormClose = () => {
    setShowForm(false)
    setEditingFilter(null)
  }

  const handleFormSuccess = () => {
    setShowForm(false)
    setEditingFilter(null)
    loadData() // 목록 새로고침
  }

  const handleDeleteFilter = async (filterId: string) => {
    if (window.confirm(t('filtersPage.filterPage.confirmDelete'))) {
      try {
        await filterApi.deleteFilter(filterId)
        await loadData()
      } catch (err) {
        setError(err instanceof Error ? err.message : t('filtersPage.filterPage.deleteError'))
      }
    }
  }

  const handleToggleFilter = async (filterId: string) => {
    try {
      const filter = filters.find((f) => f.id === filterId)
      if (filter) {
        await filterApi.updateFiltersStatus({
          filterIds: [filterId],
          isActive: !filter.isActive,
        })
        await loadData()
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : t('filtersPage.filterPage.statusChangeError'))
    }
  }

  const handleCopyFilter = async (filterId: string) => {
    try {
      await filterApi.copyFilter(filterId)
      await loadData()
    } catch (err) {
      setError(err instanceof Error ? err.message : t('filtersPage.filterPage.copyError'))
    }
  }

  const handleExportFilter = async (filterId: string) => {
    try {
      const filter = await filterApi.exportFilter(filterId)
      filterApi.downloadFilterAsJson(filter)
    } catch (err) {
      setError(err instanceof Error ? err.message : t('filtersPage.filterPage.exportError'))
    }
  }

  const handleImportFilter = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    if (!file) return

    try {
      const filterData = await filterApi.readFilterFromJson(file)
      await filterApi.importFilter(filterData)
      await loadData()
      // 파일 입력 초기화
      event.target.value = ''
    } catch (err) {
      setError(err instanceof Error ? err.message : t('filtersPage.filterPage.importError'))
    }
  }

  const handleBulkStatusUpdate = async (isActive: boolean) => {
    if (selectedFilters.length === 0) return

    try {
      await filterApi.updateFiltersStatus({
        filterIds: selectedFilters,
        isActive,
      })
      await loadData()
      setSelectedFilters([])
    } catch (err) {
      setError(err instanceof Error ? err.message : t('filtersPage.filterPage.statusChangeError'))
    }
  }

  const handlePriorityUpdate = async (filterId: string, newPriority: number) => {
    try {
      await filterApi.updateFilterPriority([{ filterId, newPriority }])
      await loadData()
    } catch (err) {
      setError(err instanceof Error ? err.message : t('filtersPage.filterPage.priorityChangeError'))
    }
  }

  if (loading) {
    return (
      <div className="flex h-64 items-center justify-center">
        <LoadingSpinner />
      </div>
    )
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      {/* 헤더 */}
      <div className="sm:flex sm:items-center sm:justify-between">
        <div>
          <h1 className="font-bold text-2xl text-gray-900">{t('filtersPage.title')}</h1>
          <p className="mt-2 text-gray-700 text-sm">
            {t('filtersPage.subtitle')}
          </p>
        </div>
        <div className="mt-4 sm:mt-0 sm:flex sm:space-x-3">
          {/* 통계 버튼 */}
          <button
            onClick={() => setShowStats(!showStats)}
            className="inline-flex items-center rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50"
          >
            <BarChart3 className="mr-2 h-4 w-4" />
            {t('filtersPage.showStats')}
          </button>

          {/* 가져오기 버튼 */}
          <label className="inline-flex cursor-pointer items-center rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50">
            <Upload className="mr-2 h-4 w-4" />
            {t('filtersPage.importFilters')}
            <input type="file" accept=".json" onChange={handleImportFilter} className="hidden" />
          </label>

          {/* 새 필터 버튼 */}
          <button
            onClick={handleCreateFilter}
            className="inline-flex items-center rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white shadow-sm hover:bg-blue-700"
          >
            <Plus className="mr-2 h-4 w-4" />{t('filtersPage.createFilter')}
          </button>
        </div>
      </div>

      {/* 오류 메시지 */}
      {error && (
        <div className="mt-4 rounded-md border border-red-200 bg-red-50 p-4">
          <div className="flex">
            <div className="ml-3">
              <h3 className="font-medium text-red-800 text-sm">{t('filtersPage.filterPage.error')}</h3>
              <div className="mt-2 text-red-700 text-sm">
                <p>{error}</p>
              </div>
              <div className="mt-4">
                <button
                  onClick={() => setError(null)}
                  className="font-medium text-red-800 text-sm hover:text-red-600"
                >
                  {t('filtersPage.filterPage.close')}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* 통계 패널 */}
      {showStats && statistics && (
        <div className="mt-6">
          <FilterStats statistics={statistics} />
        </div>
      )}

      {/* 선택된 필터에 대한 일괄 작업 */}
      {selectedFilters.length > 0 && (
        <div className="mt-6 rounded-md border border-blue-200 bg-blue-50 p-4">
          <div className="flex items-center justify-between">
            <div className="text-blue-700 text-sm">{t('filtersPage.filterPage.selectedFilters', { count: selectedFilters.length })}</div>
            <div className="space-x-2">
              <button
                onClick={() => handleBulkStatusUpdate(true)}
                className="font-medium text-blue-600 text-sm hover:text-blue-500"
              >
                {t('filtersPage.filterPage.activate')}
              </button>
              <button
                onClick={() => handleBulkStatusUpdate(false)}
                className="font-medium text-blue-600 text-sm hover:text-blue-500"
              >
                {t('filtersPage.filterPage.deactivate')}
              </button>
              <button
                onClick={() => setSelectedFilters([])}
                className="font-medium text-gray-600 text-sm hover:text-gray-500"
              >
                {t('filtersPage.filterPage.clearSelection')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* 필터 목록 */}
      <div className="mt-6">
        <FilterList
          filters={filters}
          selectedFilters={selectedFilters}
          onSelectionChange={setSelectedFilters}
          onEdit={handleEditFilter}
          onDelete={handleDeleteFilter}
          onToggle={handleToggleFilter}
          onCopy={handleCopyFilter}
          onExport={handleExportFilter}
          onPriorityUpdate={handlePriorityUpdate}
        />
      </div>

      {/* 필터 생성/수정 폼 모달 */}
      {showForm && metadata && (
        <FilterForm
          filterId={editingFilter}
          metadata={metadata}
          onClose={handleFormClose}
          onSuccess={handleFormSuccess}
        />
      )}
    </div>
  )
}

export default FiltersPage
