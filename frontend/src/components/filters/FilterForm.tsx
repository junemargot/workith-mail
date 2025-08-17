import { Plus, Save, TestTube, Trash2, X } from 'lucide-react'
import type React from 'react'
import { useCallback, useEffect, useState } from 'react'
import { filterApi } from '../../services/filterApi'
import type {
  FilterAction,
  FilterCondition,
  FilterFormData,
  FilterMetadata,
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

  const loadFilter = useCallback(async () => {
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
  }, [filterId])

  useEffect(() => {
    if (isEditing && filterId) {
      loadFilter()
    }
  }, [filterId, isEditing, loadFilter])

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
      <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
        <div className="rounded-lg bg-white p-8">
          <LoadingSpinner />
        </div>
      </div>
    )
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50 p-4">
      <div className="max-h-[90vh] w-full max-w-4xl overflow-hidden rounded-lg bg-white shadow-xl">
        {/* 헤더 */}
        <div className="flex items-center justify-between border-gray-200 border-b p-6">
          <h2 className="font-medium text-gray-900 text-lg">
            {isEditing ? '필터 수정' : '새 필터 만들기'}
          </h2>
          <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <X className="h-6 w-6" />
          </button>
        </div>

        {/* 폼 내용 */}
        <div className="max-h-[calc(90vh-150px)] overflow-y-auto">
          <form onSubmit={handleSubmit} className="space-y-6 p-6">
            {/* 오류 메시지 */}
            {error && (
              <div className="rounded-md border border-red-200 bg-red-50 p-4">
                <div className="text-red-700 text-sm">{error}</div>
              </div>
            )}

            {/* 기본 정보 */}
            <div className="space-y-4">
              <h3 className="font-medium text-gray-900 text-md">기본 정보</h3>

              <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                <div>
                  <label className="mb-1 block font-medium text-gray-700 text-sm">
                    필터 이름 *
                  </label>
                  <input
                    type="text"
                    value={formData.name}
                    onChange={(e) => setFormData((prev) => ({ ...prev, name: e.target.value }))}
                    className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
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
                      className="h-4 w-4 rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                    />
                    <span className="ml-2 text-gray-700 text-sm">필터 활성화</span>
                  </label>

                  <label className="flex items-center">
                    <input
                      type="checkbox"
                      checked={formData.applyToExisting}
                      onChange={(e) =>
                        setFormData((prev) => ({ ...prev, applyToExisting: e.target.checked }))
                      }
                      className="h-4 w-4 rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                    />
                    <span className="ml-2 text-gray-700 text-sm">기존 메일에도 적용</span>
                  </label>
                </div>
              </div>

              <div>
                <label className="mb-1 block font-medium text-gray-700 text-sm">설명</label>
                <textarea
                  value={formData.description}
                  onChange={(e) =>
                    setFormData((prev) => ({ ...prev, description: e.target.value }))
                  }
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                  rows={2}
                  placeholder="필터에 대한 설명을 입력하세요..."
                />
              </div>
            </div>

            {/* 조건 설정 */}
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="font-medium text-gray-900 text-md">조건 설정</h3>
                <button
                  type="button"
                  onClick={handleAddCondition}
                  className="inline-flex items-center rounded-md border border-transparent bg-blue-100 px-3 py-1 font-medium text-blue-700 text-sm hover:bg-blue-200"
                >
                  <Plus className="mr-1 h-4 w-4" />
                  조건 추가
                </button>
              </div>

              <div className="space-y-3">
                {formData.conditions.map((condition, index) => (
                  <div
                    key={condition.id || `new-condition-${index}`}
                    className="rounded-lg border border-gray-200 p-4"
                  >
                    <div className="mb-3 flex items-start justify-between">
                      <span className="font-medium text-gray-700 text-sm">조건 {index + 1}</span>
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

              <div className="rounded-md bg-gray-50 p-3 text-gray-500 text-xs">
                <strong>조건 조합:</strong> 모든 조건이 일치하는 메일에만 액션이 적용됩니다. (AND
                조건)
              </div>
            </div>

            {/* 액션 설정 */}
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="font-medium text-gray-900 text-md">액션 설정</h3>
                <button
                  type="button"
                  onClick={handleAddAction}
                  className="inline-flex items-center rounded-md border border-transparent bg-green-100 px-3 py-1 font-medium text-green-700 text-sm hover:bg-green-200"
                >
                  <Plus className="mr-1 h-4 w-4" />
                  액션 추가
                </button>
              </div>

              <div className="space-y-3">
                {formData.actions.map((action, index) => (
                  <div
                    key={action.id || `new-action-${index}`}
                    className="rounded-lg border border-gray-200 p-4"
                  >
                    <div className="mb-3 flex items-start justify-between">
                      <span className="font-medium text-gray-700 text-sm">액션 {index + 1}</span>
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

              <div className="rounded-md bg-gray-50 p-3 text-gray-500 text-xs">
                <strong>액션 실행:</strong> 모든 액션이 순서대로 실행됩니다.
              </div>
            </div>
          </form>
        </div>

        {/* 푸터 */}
        <div className="flex items-center justify-between border-gray-200 border-t bg-gray-50 px-6 py-4">
          <button
            type="button"
            onClick={handleTestFilter}
            disabled={!isEditing || !filterId}
            className="inline-flex items-center rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50 disabled:opacity-50"
          >
            <TestTube className="mr-2 h-4 w-4" />
            테스트
          </button>

          <div className="flex items-center space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50"
            >
              취소
            </button>
            <button
              type="submit"
              disabled={saving}
              onClick={handleSubmit}
              className="inline-flex items-center rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white shadow-sm hover:bg-blue-700 disabled:opacity-50"
            >
              {saving ? (
                <>
                  <LoadingSpinner />
                  <span className="ml-2">저장 중...</span>
                </>
              ) : (
                <>
                  <Save className="mr-2 h-4 w-4" />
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
