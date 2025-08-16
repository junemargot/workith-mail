import React, { useState } from 'react';
import { Search, Calendar, Filter, X } from 'lucide-react';
import { format } from 'date-fns';
import { ko } from 'date-fns/locale';

interface AdvancedSearchProps {
  onSearch: (params: SearchParams) => void;
  onClose: () => void;
  isOpen: boolean;
}

export interface SearchParams {
  keyword: string;
  startDate?: string;
  endDate?: string;
  from?: string;
  to?: string;
  hasAttachment?: boolean;
  isUnread?: boolean;
  isStarred?: boolean;
  mailboxType?: string;
}

export default function AdvancedSearch({ onSearch, onClose, isOpen }: AdvancedSearchProps) {
  const [searchParams, setSearchParams] = useState<SearchParams>({
    keyword: '',
  });

  const [dateRange, setDateRange] = useState({
    startDate: '',
    endDate: '',
  });

  const handleSearch = () => {
    const params: SearchParams = {
      ...searchParams,
      startDate: dateRange.startDate || undefined,
      endDate: dateRange.endDate || undefined,
    };
    onSearch(params);
  };

  const handleReset = () => {
    setSearchParams({ keyword: '' });
    setDateRange({ startDate: '', endDate: '' });
  };

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      <div className="flex items-center justify-center min-h-screen px-4">
        {/* Backdrop */}
        <div 
          className="fixed inset-0 bg-black bg-opacity-30 transition-opacity"
          onClick={onClose}
        ></div>

        {/* Modal */}
        <div className="relative bg-white rounded-lg shadow-xl max-w-2xl w-full p-6">
          {/* Header */}
          <div className="flex items-center justify-between mb-6">
            <h2 className="text-xl font-semibold text-gray-900">고급 검색</h2>
            <button
              onClick={onClose}
              className="text-gray-400 hover:text-gray-600"
            >
              <X className="w-5 h-5" />
            </button>
          </div>

          {/* Search Form */}
          <div className="space-y-4">
            {/* Keyword Search */}
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">
                검색어
              </label>
              <div className="relative">
                <input
                  type="text"
                  value={searchParams.keyword}
                  onChange={(e) => setSearchParams({ ...searchParams, keyword: e.target.value })}
                  placeholder="제목, 내용, 발신자에서 검색"
                  className="w-full pl-10 pr-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                />
                <Search className="absolute left-3 top-2.5 w-5 h-5 text-gray-400" />
              </div>
            </div>

            {/* Date Range */}
            <div className="grid grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  시작 날짜
                </label>
                <div className="relative">
                  <input
                    type="date"
                    value={dateRange.startDate}
                    onChange={(e) => setDateRange({ ...dateRange, startDate: e.target.value })}
                    className="w-full pl-10 pr-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                  />
                  <Calendar className="absolute left-3 top-2.5 w-5 h-5 text-gray-400" />
                </div>
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  종료 날짜
                </label>
                <div className="relative">
                  <input
                    type="date"
                    value={dateRange.endDate}
                    onChange={(e) => setDateRange({ ...dateRange, endDate: e.target.value })}
                    className="w-full pl-10 pr-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                  />
                  <Calendar className="absolute left-3 top-2.5 w-5 h-5 text-gray-400" />
                </div>
              </div>
            </div>

            {/* From/To Fields */}
            <div className="grid grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  발신자
                </label>
                <input
                  type="text"
                  value={searchParams.from || ''}
                  onChange={(e) => setSearchParams({ ...searchParams, from: e.target.value })}
                  placeholder="발신자 이메일"
                  className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  수신자
                </label>
                <input
                  type="text"
                  value={searchParams.to || ''}
                  onChange={(e) => setSearchParams({ ...searchParams, to: e.target.value })}
                  placeholder="수신자 이메일"
                  className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                />
              </div>
            </div>

            {/* Filters */}
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-2">
                필터 옵션
              </label>
              <div className="space-y-2">
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={searchParams.hasAttachment || false}
                    onChange={(e) => setSearchParams({ ...searchParams, hasAttachment: e.target.checked })}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-sm text-gray-700">첨부파일 있음</span>
                </label>
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={searchParams.isUnread || false}
                    onChange={(e) => setSearchParams({ ...searchParams, isUnread: e.target.checked })}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-sm text-gray-700">읽지 않은 메일</span>
                </label>
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={searchParams.isStarred || false}
                    onChange={(e) => setSearchParams({ ...searchParams, isStarred: e.target.checked })}
                    className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                  />
                  <span className="ml-2 text-sm text-gray-700">별표 메일</span>
                </label>
              </div>
            </div>

            {/* Mailbox Type */}
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">
                메일함
              </label>
              <select
                value={searchParams.mailboxType || ''}
                onChange={(e) => setSearchParams({ ...searchParams, mailboxType: e.target.value })}
                className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
              >
                <option value="">전체 메일함</option>
                <option value="INBOX">받은메일함</option>
                <option value="SENT">보낸메일함</option>
                <option value="DRAFTS">임시보관함</option>
                <option value="TRASH">휴지통</option>
              </select>
            </div>
          </div>

          {/* Actions */}
          <div className="flex justify-end space-x-3 mt-6">
            <button
              onClick={handleReset}
              className="px-4 py-2 text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 rounded-lg transition-colors"
            >
              초기화
            </button>
            <button
              onClick={handleSearch}
              className="px-4 py-2 text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-lg transition-colors"
            >
              검색
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}