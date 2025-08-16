import React from 'react';
import { ChevronDown, ArrowUpDown, Filter as FilterIcon } from 'lucide-react';

export interface SortOption {
  field: 'receivedAt' | 'subject' | 'from' | 'size';
  direction: 'asc' | 'desc';
}

export interface FilterOption {
  unread?: boolean;
  starred?: boolean;
  hasAttachment?: boolean;
  dateRange?: {
    start?: Date;
    end?: Date;
  };
}

interface MessageSortFilterProps {
  sortOption: SortOption;
  filterOption: FilterOption;
  onSortChange: (sort: SortOption) => void;
  onFilterChange: (filter: FilterOption) => void;
  totalCount: number;
  filteredCount?: number;
}

export default function MessageSortFilter({
  sortOption,
  filterOption,
  onSortChange,
  onFilterChange,
  totalCount,
  filteredCount,
}: MessageSortFilterProps) {
  const [showSortMenu, setShowSortMenu] = React.useState(false);
  const [showFilterMenu, setShowFilterMenu] = React.useState(false);

  const sortOptions = [
    { field: 'receivedAt', label: '날짜' },
    { field: 'subject', label: '제목' },
    { field: 'from', label: '발신자' },
    { field: 'size', label: '크기' },
  ] as const;

  const handleSortSelect = (field: SortOption['field']) => {
    if (sortOption.field === field) {
      // 같은 필드 클릭 시 방향 전환
      onSortChange({
        field,
        direction: sortOption.direction === 'asc' ? 'desc' : 'asc',
      });
    } else {
      // 다른 필드 클릭 시
      onSortChange({
        field,
        direction: field === 'receivedAt' ? 'desc' : 'asc',
      });
    }
    setShowSortMenu(false);
  };

  const handleFilterToggle = (key: keyof FilterOption) => {
    onFilterChange({
      ...filterOption,
      [key]: !filterOption[key],
    });
  };

  const activeFilterCount = Object.values(filterOption).filter(v => v === true).length;

  return (
    <div className="flex items-center justify-between px-6 py-3 bg-gray-50 border-b border-gray-200">
      <div className="flex items-center space-x-4">
        {/* Sort Dropdown */}
        <div className="relative">
          <button
            onClick={() => setShowSortMenu(!showSortMenu)}
            className="flex items-center px-3 py-1.5 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50"
          >
            <ArrowUpDown className="w-4 h-4 mr-2" />
            정렬: {sortOptions.find(o => o.field === sortOption.field)?.label}
            {sortOption.direction === 'desc' ? ' ↓' : ' ↑'}
            <ChevronDown className="w-4 h-4 ml-2" />
          </button>

          {showSortMenu && (
            <div className="absolute left-0 z-10 mt-2 w-48 bg-white rounded-lg shadow-lg border border-gray-200">
              {sortOptions.map((option) => (
                <button
                  key={option.field}
                  onClick={() => handleSortSelect(option.field)}
                  className={`w-full text-left px-4 py-2 text-sm hover:bg-gray-50 ${
                    sortOption.field === option.field
                      ? 'font-medium text-blue-600 bg-blue-50'
                      : 'text-gray-700'
                  }`}
                >
                  <div className="flex items-center justify-between">
                    <span>{option.label}</span>
                    {sortOption.field === option.field && (
                      <span className="text-xs">
                        {sortOption.direction === 'desc' ? '내림차순' : '오름차순'}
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
            onClick={() => setShowFilterMenu(!showFilterMenu)}
            className="flex items-center px-3 py-1.5 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50"
          >
            <FilterIcon className="w-4 h-4 mr-2" />
            필터
            {activeFilterCount > 0 && (
              <span className="ml-2 px-1.5 py-0.5 text-xs font-semibold text-white bg-blue-600 rounded-full">
                {activeFilterCount}
              </span>
            )}
            <ChevronDown className="w-4 h-4 ml-2" />
          </button>

          {showFilterMenu && (
            <div className="absolute left-0 z-10 mt-2 w-56 bg-white rounded-lg shadow-lg border border-gray-200 p-4">
              <div className="space-y-3">
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={filterOption.unread || false}
                    onChange={() => handleFilterToggle('unread')}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-sm text-gray-700">읽지 않은 메일만</span>
                </label>
                
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={filterOption.starred || false}
                    onChange={() => handleFilterToggle('starred')}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-sm text-gray-700">별표 메일만</span>
                </label>
                
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={filterOption.hasAttachment || false}
                    onChange={() => handleFilterToggle('hasAttachment')}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-sm text-gray-700">첨부파일 있음</span>
                </label>
              </div>

              {activeFilterCount > 0 && (
                <button
                  onClick={() => onFilterChange({})}
                  className="mt-3 w-full text-center text-sm text-blue-600 hover:text-blue-700"
                >
                  필터 초기화
                </button>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Count Display */}
      <div className="text-sm text-gray-600">
        {filteredCount !== undefined && filteredCount !== totalCount ? (
          <>
            <span className="font-medium">{filteredCount}</span>
            <span className="text-gray-400"> / </span>
            <span>{totalCount}</span>
            <span className="text-gray-400"> 메일</span>
          </>
        ) : (
          <>
            <span className="font-medium">{totalCount}</span>
            <span className="text-gray-400"> 메일</span>
          </>
        )}
      </div>
    </div>
  );
}