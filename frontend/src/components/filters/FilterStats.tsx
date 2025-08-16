import { Activity, BarChart3, Filter, Zap } from 'lucide-react'
import type React from 'react'
import type { FilterStatistics } from '../../types/filter'

interface FilterStatsProps {
  statistics: FilterStatistics
}

const FilterStats: React.FC<FilterStatsProps> = ({ statistics }) => {
  return (
    <div className="bg-white shadow rounded-lg p-6">
      <div className="flex items-center mb-6">
        <BarChart3 className="h-6 w-6 text-blue-600 mr-2" />
        <h2 className="text-lg font-medium text-gray-900">필터 사용 통계</h2>
      </div>

      {/* 요약 통계 */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 mb-8">
        <div className="bg-blue-50 rounded-lg p-4">
          <div className="flex items-center">
            <Filter className="h-8 w-8 text-blue-600" />
            <div className="ml-3">
              <p className="text-sm font-medium text-blue-900">전체 필터</p>
              <p className="text-2xl font-semibold text-blue-900">{statistics.totalFilters}</p>
            </div>
          </div>
        </div>

        <div className="bg-green-50 rounded-lg p-4">
          <div className="flex items-center">
            <Activity className="h-8 w-8 text-green-600" />
            <div className="ml-3">
              <p className="text-sm font-medium text-green-900">활성 필터</p>
              <p className="text-2xl font-semibold text-green-900">{statistics.activeFilters}</p>
            </div>
          </div>
        </div>

        <div className="bg-gray-50 rounded-lg p-4">
          <div className="flex items-center">
            <Activity className="h-8 w-8 text-gray-600" />
            <div className="ml-3">
              <p className="text-sm font-medium text-gray-900">비활성 필터</p>
              <p className="text-2xl font-semibold text-gray-900">{statistics.inactiveFilters}</p>
            </div>
          </div>
        </div>

        <div className="bg-purple-50 rounded-lg p-4">
          <div className="flex items-center">
            <Zap className="h-8 w-8 text-purple-600" />
            <div className="ml-3">
              <p className="text-sm font-medium text-purple-900">총 실행 횟수</p>
              <p className="text-2xl font-semibold text-purple-900">
                {statistics.totalExecutions.toLocaleString()}
              </p>
            </div>
          </div>
        </div>
      </div>

      {/* 활성화 비율 */}
      <div className="mb-8">
        <div className="flex items-center justify-between mb-2">
          <span className="text-sm font-medium text-gray-700">필터 활성화 비율</span>
          <span className="text-sm text-gray-500">
            {statistics.totalFilters > 0
              ? Math.round((statistics.activeFilters / statistics.totalFilters) * 100)
              : 0}
            %
          </span>
        </div>
        <div className="w-full bg-gray-200 rounded-full h-2">
          <div
            className="bg-green-600 h-2 rounded-full"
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
          <h3 className="text-md font-medium text-gray-900 mb-4">가장 많이 실행된 필터</h3>
          <div className="space-y-3">
            {statistics.topFilters.map((filter, index) => (
              <div
                key={filter.id}
                className="flex items-center justify-between p-3 bg-gray-50 rounded-lg"
              >
                <div className="flex items-center space-x-3">
                  <div
                    className={`
                    flex items-center justify-center w-6 h-6 rounded-full text-xs font-medium
                    ${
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
                    <p className="text-sm font-medium text-gray-900">{filter.name}</p>
                    {filter.description && (
                      <p className="text-xs text-gray-500 truncate max-w-md">
                        {filter.description}
                      </p>
                    )}
                  </div>
                </div>
                <div className="text-right">
                  <p className="text-sm font-medium text-gray-900">
                    {filter.stats?.executionCount?.toLocaleString() || 0}회
                  </p>
                  <div className="flex items-center space-x-2">
                    <span
                      className={`
                      inline-flex items-center px-2 py-1 rounded-full text-xs font-medium
                      ${
                        filter.isActive
                          ? 'bg-green-100 text-green-800'
                          : 'bg-gray-100 text-gray-800'
                      }
                    `}
                    >
                      {filter.isActive ? '활성' : '비활성'}
                    </span>
                    <span className="text-xs text-gray-500">조건 {filter.conditionCount}개</span>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* 필터가 없는 경우 */}
      {statistics.totalFilters === 0 && (
        <div className="text-center py-8">
          <Filter className="mx-auto h-12 w-12 text-gray-400" />
          <h3 className="mt-2 text-sm font-medium text-gray-900">필터가 없습니다</h3>
          <p className="mt-1 text-sm text-gray-500">필터를 생성하면 여기에 통계가 표시됩니다.</p>
        </div>
      )}
    </div>
  )
}

export default FilterStats
