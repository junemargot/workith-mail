import { Activity, BarChart3, Filter, Zap } from 'lucide-react'
import type React from 'react'
import { useTranslation } from 'react-i18next'
import type { FilterStatistics } from '../../types/filter'

interface FilterStatsProps {
  statistics: FilterStatistics
}

const FilterStats: React.FC<FilterStatsProps> = ({ statistics }) => {
  const { t } = useTranslation()
  
  return (
    <div className="rounded-lg bg-white p-6 shadow">
      <div className="mb-6 flex items-center">
        <BarChart3 className="mr-2 h-6 w-6 text-blue-600" />
        <h2 className="font-medium text-gray-900 text-lg">{t('filtersPage.filterStats.title')}</h2>
      </div>

      {/* 요약 통계 */}
      <div className="mb-8 grid grid-cols-1 gap-6 md:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-lg bg-blue-50 p-4">
          <div className="flex items-center">
            <Filter className="h-8 w-8 text-blue-600" />
            <div className="ml-3">
              <p className="font-medium text-blue-900 text-sm">{t('filtersPage.filterStats.totalFilters')}</p>
              <p className="font-semibold text-2xl text-blue-900">{statistics.totalFilters}</p>
            </div>
          </div>
        </div>

        <div className="rounded-lg bg-green-50 p-4">
          <div className="flex items-center">
            <Activity className="h-8 w-8 text-green-600" />
            <div className="ml-3">
              <p className="font-medium text-green-900 text-sm">{t('filtersPage.filterStats.activeFilters')}</p>
              <p className="font-semibold text-2xl text-green-900">{statistics.activeFilters}</p>
            </div>
          </div>
        </div>

        <div className="rounded-lg bg-gray-50 p-4">
          <div className="flex items-center">
            <Activity className="h-8 w-8 text-gray-600" />
            <div className="ml-3">
              <p className="font-medium text-gray-900 text-sm">{t('filtersPage.filterStats.inactiveFilters')}</p>
              <p className="font-semibold text-2xl text-gray-900">{statistics.inactiveFilters}</p>
            </div>
          </div>
        </div>

        <div className="rounded-lg bg-purple-50 p-4">
          <div className="flex items-center">
            <Zap className="h-8 w-8 text-purple-600" />
            <div className="ml-3">
              <p className="font-medium text-purple-900 text-sm">{t('filtersPage.filterStats.totalExecutions')}</p>
              <p className="font-semibold text-2xl text-purple-900">
                {statistics.totalExecutions.toLocaleString()}
              </p>
            </div>
          </div>
        </div>
      </div>

      {/* 활성화 비율 */}
      <div className="mb-8">
        <div className="mb-2 flex items-center justify-between">
          <span className="font-medium text-gray-700 text-sm">{t('filtersPage.filterStats.activationRate')}</span>
          <span className="text-gray-500 text-sm">
            {statistics.totalFilters > 0
              ? Math.round((statistics.activeFilters / statistics.totalFilters) * 100)
              : 0}
            %
          </span>
        </div>
        <div className="h-2 w-full rounded-full bg-gray-200">
          <div
            className="h-2 rounded-full bg-green-600"
            style={{
              width:
                statistics.totalFilters > 0
                  ? `${(statistics.activeFilters / statistics.totalFilters) * 100}%`
                  : '0%',
            }}
          ></div>
        </div>
      </div>

      {/* 상위 필터 목록 */}
      {statistics.topFilters && statistics.topFilters.length > 0 && (
        <div>
          <h3 className="mb-4 font-medium text-gray-900 text-md">{t('filtersPage.filterStats.mostExecutedFilters')}</h3>
          <div className="space-y-3">
            {statistics.topFilters.map((filter, index) => (
              <div
                key={filter.id}
                className="flex items-center justify-between rounded-lg bg-gray-50 p-3"
              >
                <div className="flex items-center space-x-3">
                  <div
                    className={`flex h-6 w-6 items-center justify-center rounded-full font-medium text-xs ${
                      index === 0
                        ? 'bg-yellow-100 text-yellow-800'
                        : index === 1
                          ? 'bg-gray-100 text-gray-800'
                          : index === 2
                            ? 'bg-orange-100 text-orange-800'
                            : 'bg-blue-100 text-blue-800'
                    }
                  `}
                  >
                    {index + 1}
                  </div>
                  <div>
                    <p className="font-medium text-gray-900 text-sm">{filter.name}</p>
                    {filter.description && (
                      <p className="max-w-md truncate text-gray-500 text-xs">
                        {filter.description}
                      </p>
                    )}
                  </div>
                </div>
                <div className="text-right">
                  <p className="font-medium text-gray-900 text-sm">
                    {filter.stats?.executionCount?.toLocaleString() || 0}{t('filtersPage.filterStats.executions')}
                  </p>
                  <div className="flex items-center space-x-2">
                    <span
                      className={`inline-flex items-center rounded-full px-2 py-1 font-medium text-xs ${
                        filter.isActive
                          ? 'bg-green-100 text-green-800'
                          : 'bg-gray-100 text-gray-800'
                      }
                    `}
                    >
                      {filter.isActive ? t('filtersPage.filterStats.active') : t('filtersPage.filterStats.inactive')}
                    </span>
                    <span className="text-gray-500 text-xs">{t('filtersPage.filterStats.conditions', { count: filter.conditionCount })}</span>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* 필터가 없는 경우 */}
      {statistics.totalFilters === 0 && (
        <div className="py-8 text-center">
          <Filter className="mx-auto h-12 w-12 text-gray-400" />
          <h3 className="mt-2 font-medium text-gray-900 text-sm">{t('filtersPage.filterStats.noFilters')}</h3>
          <p className="mt-1 text-gray-500 text-sm">{t('filtersPage.filterStats.createFilterToSeeStats')}</p>
        </div>
      )}
    </div>
  )
}

export default FilterStats
