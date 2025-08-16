import React, { useState, useEffect } from 'react';
import { Plus, Settings, Download, Upload, BarChart3 } from 'lucide-react';
import { FilterSummary, FilterStatistics, FilterMetadata } from '../types/filter';
import { filterApi } from '../services/filterApi';
import FilterList from '../components/filters/FilterList';
import FilterForm from '../components/filters/FilterForm';
import FilterStats from '../components/filters/FilterStats';
import LoadingSpinner from '../components/ui/LoadingSpinner';

const FiltersPage: React.FC = () => {
  const [filters, setFilters] = useState<FilterSummary[]>([]);
  const [statistics, setStatistics] = useState<FilterStatistics | null>(null);
  const [metadata, setMetadata] = useState<FilterMetadata | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  
  // UI 상태
  const [showForm, setShowForm] = useState(false);
  const [showStats, setShowStats] = useState(false);
  const [editingFilter, setEditingFilter] = useState<string | null>(null);
  const [selectedFilters, setSelectedFilters] = useState<string[]>([]);

  useEffect(() => {
    loadData();
  }, []);

  const loadData = async () => {
    try {
      setLoading(true);
      const [filtersData, statsData, metadataData] = await Promise.all([
        filterApi.getUserFilters(),
        filterApi.getFilterStatistics(),
        filterApi.getFilterMetadata()
      ]);
      
      setFilters(filtersData);
      setStatistics(statsData);
      setMetadata(metadataData);
      setError(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : '데이터를 불러오는 중 오류가 발생했습니다.');
    } finally {
      setLoading(false);
    }
  };

  const handleCreateFilter = () => {
    setEditingFilter(null);
    setShowForm(true);
  };

  const handleEditFilter = (filterId: string) => {
    setEditingFilter(filterId);
    setShowForm(true);
  };

  const handleFormClose = () => {
    setShowForm(false);
    setEditingFilter(null);
  };

  const handleFormSuccess = () => {
    setShowForm(false);
    setEditingFilter(null);
    loadData(); // 목록 새로고침
  };

  const handleDeleteFilter = async (filterId: string) => {
    if (window.confirm('이 필터를 삭제하시겠습니까?')) {
      try {
        await filterApi.deleteFilter(filterId);
        await loadData();
      } catch (err) {
        setError(err instanceof Error ? err.message : '필터 삭제 중 오류가 발생했습니다.');
      }
    }
  };

  const handleToggleFilter = async (filterId: string) => {
    try {
      const filter = filters.find(f => f.id === filterId);
      if (filter) {
        await filterApi.updateFiltersStatus({
          filterIds: [filterId],
          isActive: !filter.isActive
        });
        await loadData();
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : '필터 상태 변경 중 오류가 발생했습니다.');
    }
  };

  const handleCopyFilter = async (filterId: string) => {
    try {
      await filterApi.copyFilter(filterId);
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : '필터 복사 중 오류가 발생했습니다.');
    }
  };

  const handleExportFilter = async (filterId: string) => {
    try {
      const filter = await filterApi.exportFilter(filterId);
      filterApi.downloadFilterAsJson(filter);
    } catch (err) {
      setError(err instanceof Error ? err.message : '필터 내보내기 중 오류가 발생했습니다.');
    }
  };

  const handleImportFilter = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (!file) return;

    try {
      const filterData = await filterApi.readFilterFromJson(file);
      await filterApi.importFilter(filterData);
      await loadData();
      // 파일 입력 초기화
      event.target.value = '';
    } catch (err) {
      setError(err instanceof Error ? err.message : '필터 가져오기 중 오류가 발생했습니다.');
    }
  };

  const handleBulkStatusUpdate = async (isActive: boolean) => {
    if (selectedFilters.length === 0) return;

    try {
      await filterApi.updateFiltersStatus({
        filterIds: selectedFilters,
        isActive
      });
      await loadData();
      setSelectedFilters([]);
    } catch (err) {
      setError(err instanceof Error ? err.message : '필터 상태 변경 중 오류가 발생했습니다.');
    }
  };

  const handlePriorityUpdate = async (filterId: string, newPriority: number) => {
    try {
      await filterApi.updateFilterPriority([{ filterId, newPriority }]);
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : '우선순위 변경 중 오류가 발생했습니다.');
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <LoadingSpinner />
      </div>
    );
  }

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      {/* 헤더 */}
      <div className="sm:flex sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">메일 필터</h1>
          <p className="mt-2 text-sm text-gray-700">
            자동으로 메일을 분류하고 처리할 규칙을 설정하세요.
          </p>
        </div>
        <div className="mt-4 sm:mt-0 sm:flex sm:space-x-3">
          {/* 통계 버튼 */}
          <button
            onClick={() => setShowStats(!showStats)}
            className="inline-flex items-center px-4 py-2 border border-gray-300 rounded-md shadow-sm text-sm font-medium text-gray-700 bg-white hover:bg-gray-50"
          >
            <BarChart3 className="h-4 w-4 mr-2" />
            통계
          </button>

          {/* 가져오기 버튼 */}
          <label className="inline-flex items-center px-4 py-2 border border-gray-300 rounded-md shadow-sm text-sm font-medium text-gray-700 bg-white hover:bg-gray-50 cursor-pointer">
            <Upload className="h-4 w-4 mr-2" />
            가져오기
            <input
              type="file"
              accept=".json"
              onChange={handleImportFilter}
              className="hidden"
            />
          </label>

          {/* 새 필터 버튼 */}
          <button
            onClick={handleCreateFilter}
            className="inline-flex items-center px-4 py-2 border border-transparent rounded-md shadow-sm text-sm font-medium text-white bg-blue-600 hover:bg-blue-700"
          >
            <Plus className="h-4 w-4 mr-2" />
            새 필터
          </button>
        </div>
      </div>

      {/* 오류 메시지 */}
      {error && (
        <div className="mt-4 bg-red-50 border border-red-200 rounded-md p-4">
          <div className="flex">
            <div className="ml-3">
              <h3 className="text-sm font-medium text-red-800">오류</h3>
              <div className="mt-2 text-sm text-red-700">
                <p>{error}</p>
              </div>
              <div className="mt-4">
                <button
                  onClick={() => setError(null)}
                  className="text-sm font-medium text-red-800 hover:text-red-600"
                >
                  닫기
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
        <div className="mt-6 bg-blue-50 border border-blue-200 rounded-md p-4">
          <div className="flex items-center justify-between">
            <div className="text-sm text-blue-700">
              {selectedFilters.length}개의 필터가 선택됨
            </div>
            <div className="space-x-2">
              <button
                onClick={() => handleBulkStatusUpdate(true)}
                className="text-sm font-medium text-blue-600 hover:text-blue-500"
              >
                활성화
              </button>
              <button
                onClick={() => handleBulkStatusUpdate(false)}
                className="text-sm font-medium text-blue-600 hover:text-blue-500"
              >
                비활성화
              </button>
              <button
                onClick={() => setSelectedFilters([])}
                className="text-sm font-medium text-gray-600 hover:text-gray-500"
              >
                선택 해제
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
  );
};

export default FiltersPage;