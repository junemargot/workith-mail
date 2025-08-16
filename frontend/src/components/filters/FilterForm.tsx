import { Plus, Save, TestTube, Trash2, X } from 'lucide-react'
import type React from 'react'
import { useEffect, useState } from 'react'
import { filterApi } from '../../services/filterApi'
import {
  Filter,
  type FilterAction,
  type FilterCondition,
  type FilterFormData,
  type FilterMetadata,
} from '../../types/filter'
import LoadingSpinner from '../ui/LoadingSpinner'
import ActionBuilder from './ActionBuilder'
import ConditionBuilder from './ConditionBuilder'
import FilterTest from './FilterTest'

interface FilterFormProps {
  filterId?: string | null
  metadata: FilterMetadata
  onClose: () => void
  onSuccess: () => void
}

const FilterForm: React.FC<FilterFormProps> = ({ filterId, metadata, onClose, onSuccess }) => {
  const [formData, setFormData] = useState<FilterFormData>({
    name: '',
    description: '',
    isActive: true,
    applyToExisting: false,
    conditions: [
      { conditionType: '', operator: '', value: '', caseSensitive: false, isRegex: false },
    ],
    actions: [{ actionType: '', actionValue: '', sortOrder: 0 }],
  })

  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [showTest, setShowTest] = useState(false)

  const isEditing = !!filterId

  useEffect(() => {
    if (isEditing && filterId) {
      loadFilter()
    }
  }, [filterId, isEditing])

  const loadFilter = async () => {
    if (!filterId) return

    try {
      setLoading(true)
      const filter = await filterApi.getFilter(filterId)

      setFormData({
        name: filter.name,
        description: filter.description || '',
        isActive: filter.isActive,
        applyToExisting: filter.applyToExisting || false,
        conditions:
          filter.conditions.length > 0
            ? filter.conditions
            : [
                {
                  conditionType: '',
                  operator: '',
                  value: '',
                  caseSensitive: false,
                  isRegex: false,
                },
              ],
        actions:
          filter.actions.length > 0
            ? filter.actions
            : [{ actionType: '', actionValue: '', sortOrder: 0 }],
      })
    } catch (err) {
      setError(err instanceof Error ? err.message : '필터를 불러오는 중 오류가 발생했습니다.')
    } finally {
      setLoading(false)
    }
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()

    // 유효성 검사
    if (!formData.name.trim()) {
      setError('필터 이름을 입력해주세요.')
      return
    }

    if (formData.conditions.some((c) => !c.conditionType || !c.operator)) {
      setError('모든 조건을 완성해주세요.')
      return
    }

    if (formData.actions.some((a) => !a.actionType)) {
      setError('모든 액션을 완성해주세요.')
      return
    }

    try {
      setSaving(true)
      setError(null)

      const request = {
        name: formData.name.trim(),
        description: formData.description.trim() || undefined,
        isActive: formData.isActive,
        applyToExisting: formData.applyToExisting,
        conditions: formData.conditions.filter((c) => c.conditionType && c.operator),
        actions: formData.actions.filter((a) => a.actionType),
      }

      if (isEditing && filterId) {
        await filterApi.updateFilter(filterId, request)
      } else {
        await filterApi.createFilter(request)
      }

      onSuccess()
    } catch (err) {
      setError(err instanceof Error ? err.message : '필터 저장 중 오류가 발생했습니다.')
    } finally {
      setSaving(false)
    }
  }

  const handleAddCondition = () => {
    setFormData((prev) => ({
      ...prev,
      conditions: [
        ...prev.conditions,
        { conditionType: '', operator: '', value: '', caseSensitive: false, isRegex: false },
      ],
    }))
  }

  const handleRemoveCondition = (index: number) => {
    if (formData.conditions.length <= 1) return

    setFormData((prev) => ({
      ...prev,
      conditions: prev.conditions.filter((_, i) => i !== index),
    }))
  }

  const handleConditionChange = (index: number, condition: FilterCondition) => {
    setFormData((prev) => ({
      ...prev,
      conditions: prev.conditions.map((c, i) => (i === index ? condition : c)),
    }))
  }

  const handleAddAction = () => {
    setFormData((prev) => ({
      ...prev,
      actions: [
        ...prev.actions,
        { actionType: '', actionValue: '', sortOrder: prev.actions.length },
      ],
    }))
  }

  const handleRemoveAction = (index: number) => {
    if (formData.actions.length <= 1) return

    setFormData((prev) => ({
      ...prev,
      actions: prev.actions.filter((_, i) => i !== index),
    }))
  }

  const handleActionChange = (index: number, action: FilterAction) => {
    setFormData((prev) => ({
      ...prev,
      actions: prev.actions.map((a, i) => (i === index ? action : a)),
    }))
  }

  const handleTestFilter = () => {
    if (!isEditing || !filterId) {
      setError('필터를 먼저 저장한 후 테스트할 수 있습니다.')
      return
    }
    setShowTest(true)
  }

  if (loading) {
    return (
      <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50">
        <div className="bg-white rounded-lg p-8">
          <LoadingSpinner />
        </div>
      </div>
    )
  }

  return (
    <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
      <div className="bg-white rounded-lg shadow-xl max-w-4xl w-full max-h-[90vh] overflow-hidden">
        {/* 헤더 */}
        <div className="flex items-center justify-between p-6 border-b border-gray-200">
          <h2 className="text-lg font-medium text-gray-900">
            {isEditing ? '필터 수정' : '새 필터 만들기'}
          </h2>
          <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <X className="h-6 w-6" />
          </button>
        </div>

        {/* 폼 내용 */}
        <div className="overflow-y-auto max-h-[calc(90vh-150px)]">
          <form onSubmit={handleSubmit} className="p-6 space-y-6">
            {/* 오류 메시지 */}
            {error && (
              <div className="bg-red-50 border border-red-200 rounded-md p-4">
                <div className="text-sm text-red-700">{error}</div>
              </div>
            )}

            {/* 기본 정보 */}
            <div className="space-y-4">
              <h3 className="text-md font-medium text-gray-900">기본 정보</h3>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">
                    필터 이름 *
                  </label>
                  <input
                    type="text"
                    value={formData.name}
                    onChange={(e) => setFormData((prev) => ({ ...prev, name: e.target.value }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
                    placeholder="예: 스팸 메일 필터링"
                    required
                  />
                </div>

                <div className="space-y-3">
                  <label className="flex items-center">
                    <input
                      type="checkbox"
                      checked={formData.isActive}
                      onChange={(e) =>
                        setFormData((prev) => ({ ...prev, isActive: e.target.checked }))
                      }
                      className="h-4 w-4 text-blue-600 border-gray-300 rounded focus:ring-blue-500"
                    />
                    <span className="ml-2 text-sm text-gray-700">필터 활성화</span>
                  </label>

                  <label className="flex items-center">
                    <input
                      type="checkbox"
                      checked={formData.applyToExisting}
                      onChange={(e) =>
                        setFormData((prev) => ({ ...prev, applyToExisting: e.target.checked }))
                      }
                      className="h-4 w-4 text-blue-600 border-gray-300 rounded focus:ring-blue-500"
                    />
                    <span className="ml-2 text-sm text-gray-700">기존 메일에도 적용</span>
                  </label>
                </div>
              </div>

              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">설명</label>
                <textarea
                  value={formData.description}
                  onChange={(e) =>
                    setFormData((prev) => ({ ...prev, description: e.target.value }))
                  }
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
                  rows={2}
                  placeholder="필터에 대한 설명을 입력하세요..."
                />
              </div>
            </div>

            {/* 조건 설정 */}
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-md font-medium text-gray-900">조건 설정</h3>
                <button
                  type="button"
                  onClick={handleAddCondition}
                  className="inline-flex items-center px-3 py-1 border border-transparent text-sm font-medium rounded-md text-blue-700 bg-blue-100 hover:bg-blue-200"
                >
                  <Plus className="h-4 w-4 mr-1" />
                  조건 추가
                </button>
              </div>

              <div className="space-y-3">
                {formData.conditions.map((condition, index) => (
                  <div key={index} className="border border-gray-200 rounded-lg p-4">
                    <div className="flex items-start justify-between mb-3">
                      <span className="text-sm font-medium text-gray-700">조건 {index + 1}</span>
                      {formData.conditions.length > 1 && (
                        <button
                          type="button"
                          onClick={() => handleRemoveCondition(index)}
                          className="text-red-600 hover:text-red-800"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      )}
                    </div>

                    <ConditionBuilder
                      condition={condition}
                      metadata={metadata}
                      onChange={(updatedCondition) =>
                        handleConditionChange(index, updatedCondition)
                      }
                    />
                  </div>
                ))}
              </div>

              <div className="text-xs text-gray-500 bg-gray-50 p-3 rounded-md">
                <strong>조건 조합:</strong> 모든 조건이 일치하는 메일에만 액션이 적용됩니다. (AND
                조건)
              </div>
            </div>

            {/* 액션 설정 */}
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-md font-medium text-gray-900">액션 설정</h3>
                <button
                  type="button"
                  onClick={handleAddAction}
                  className="inline-flex items-center px-3 py-1 border border-transparent text-sm font-medium rounded-md text-green-700 bg-green-100 hover:bg-green-200"
                >
                  <Plus className="h-4 w-4 mr-1" />
                  액션 추가
                </button>
              </div>

              <div className="space-y-3">
                {formData.actions.map((action, index) => (
                  <div key={index} className="border border-gray-200 rounded-lg p-4">
                    <div className="flex items-start justify-between mb-3">
                      <span className="text-sm font-medium text-gray-700">액션 {index + 1}</span>
                      {formData.actions.length > 1 && (
                        <button
                          type="button"
                          onClick={() => handleRemoveAction(index)}
                          className="text-red-600 hover:text-red-800"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      )}
                    </div>

                    <ActionBuilder
                      action={action}
                      metadata={metadata}
                      onChange={(updatedAction) => handleActionChange(index, updatedAction)}
                    />
                  </div>
                ))}
              </div>

              <div className="text-xs text-gray-500 bg-gray-50 p-3 rounded-md">
                <strong>액션 실행:</strong> 모든 액션이 순서대로 실행됩니다.
              </div>
            </div>
          </form>
        </div>

        {/* 푸터 */}
        <div className="flex items-center justify-between px-6 py-4 border-t border-gray-200 bg-gray-50">
          <button
            type="button"
            onClick={handleTestFilter}
            disabled={!isEditing || !filterId}
            className="inline-flex items-center px-4 py-2 border border-gray-300 rounded-md shadow-sm text-sm font-medium text-gray-700 bg-white hover:bg-gray-50 disabled:opacity-50"
          >
            <TestTube className="h-4 w-4 mr-2" />
            테스트
          </button>

          <div className="flex items-center space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 border border-gray-300 rounded-md shadow-sm text-sm font-medium text-gray-700 bg-white hover:bg-gray-50"
            >
              취소
            </button>
            <button
              type="submit"
              disabled={saving}
              onClick={handleSubmit}
              className="inline-flex items-center px-4 py-2 border border-transparent rounded-md shadow-sm text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-50"
            >
              {saving ? (
                <>
                  <LoadingSpinner />
                  <span className="ml-2">저장 중...</span>
                </>
              ) : (
                <>
                  <Save className="h-4 w-4 mr-2" />
                  {isEditing ? '수정' : '생성'}
                </>
              )}
            </button>
          </div>
        </div>

        {/* 필터 테스트 모달 */}
        {showTest && filterId && (
          <FilterTest filterId={filterId} onClose={() => setShowTest(false)} />
        )}
      </div>
    </div>
  )
}

export default FilterForm
