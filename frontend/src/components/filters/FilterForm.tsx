import { Plus, Save, TestTube, Trash2, X } from 'lucide-react'
import type React from 'react'
import { useCallback, useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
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
  const { t } = useTranslation()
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
      setError(err instanceof Error ? err.message : t('filtersPage.form.loadError'))
    } finally {
      setLoading(false)
    }
  }, [filterId, t])

  useEffect(() => {
    if (isEditing && filterId) {
      loadFilter()
    }
  }, [filterId, isEditing, loadFilter])

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()

    // 유효성 검사
    if (!formData.name.trim()) {
      setError(t('filtersPage.form.validation.nameRequired'))
      return
    }

    if (formData.conditions.some((c) => !c.conditionType || !c.operator)) {
      setError(t('filtersPage.form.validation.conditionsRequired'))
      return
    }

    if (formData.actions.some((a) => !a.actionType)) {
      setError(t('filtersPage.form.validation.actionsRequired'))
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
      setError(err instanceof Error ? err.message : t('filtersPage.form.saveError'))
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
      setError(t('filtersPage.form.testError'))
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
              {isEditing ? t('filtersPage.form.editTitle') : t('filtersPage.form.title')}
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
              <h3 className="font-medium text-gray-900 text-md">
                {t('filtersPage.form.basicInfoTitle')}
              </h3>

              <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                <div>
                  <label className="mb-1 block font-medium text-gray-700 text-sm">
                    {t('filtersPage.form.nameLabel')} *
                  </label>
                  <input
                    type="text"
                    value={formData.name}
                    onChange={(e) => setFormData((prev) => ({ ...prev, name: e.target.value }))}
                    className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                    placeholder={t('filtersPage.form.namePlaceholder')}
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
                    <span className="ml-2 text-gray-700 text-sm">
                      {t('filtersPage.form.activeFilter')}
                    </span>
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
                    <span className="ml-2 text-gray-700 text-sm">
                      {t('filtersPage.form.applyToExisting')}
                    </span>
                  </label>
                </div>
              </div>

              <div>
                <label className="mb-1 block font-medium text-gray-700 text-sm">
                  {t('filtersPage.form.descriptionLabel')}
                </label>
                <textarea
                  value={formData.description}
                  onChange={(e) =>
                    setFormData((prev) => ({ ...prev, description: e.target.value }))
                  }
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                  rows={2}
                  placeholder={t('filtersPage.form.descriptionPlaceholder')}
                />
              </div>
            </div>

            {/* 조건 설정 */}
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="font-medium text-gray-900 text-md">
                  {t('filtersPage.form.conditionSettingTitle')}
                </h3>
                <button
                  type="button"
                  onClick={handleAddCondition}
                  className="inline-flex items-center rounded-md border border-transparent bg-blue-100 px-3 py-1 font-medium text-blue-700 text-sm hover:bg-blue-200"
                >
                  <Plus className="mr-1 h-4 w-4" />
                  {t('filtersPage.form.addCondition')}
                </button>
              </div>

              <div className="space-y-3">
                {formData.conditions.map((condition, index) => (
                  <div
                    key={condition.id || `new-condition-${index}`}
                    className="rounded-lg border border-gray-200 p-4"
                  >
                    <div className="mb-3 flex items-start justify-between">
                      <span className="font-medium text-gray-700 text-sm">
                        {t('filtersPage.form.conditionNumber', { number: index + 1 })}
                      </span>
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
                <strong>{t('filtersPage.form.conditionCombination')}</strong>
                {t('filtersPage.form.conditionCombinationDescription')}
              </div>
            </div>

            {/* 액션 설정 */}
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="font-medium text-gray-900 text-md">
                  {t('filtersPage.form.actionSettingTitle')}
                </h3>
                <button
                  type="button"
                  onClick={handleAddAction}
                  className="inline-flex items-center rounded-md border border-transparent bg-green-100 px-3 py-1 font-medium text-green-700 text-sm hover:bg-green-200"
                >
                  <Plus className="mr-1 h-4 w-4" />
                  {t('filtersPage.form.addAction')}
                </button>
              </div>

              <div className="space-y-3">
                {formData.actions.map((action, index) => (
                  <div
                    key={action.id || `new-action-${index}`}
                    className="rounded-lg border border-gray-200 p-4"
                  >
                    <div className="mb-3 flex items-start justify-between">
                      <span className="font-medium text-gray-700 text-sm">
                        {t('filtersPage.form.actionNumber', { number: index + 1 })}
                      </span>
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
                <strong>{t('filtersPage.form.actionExecution')}</strong>
                {t('filtersPage.form.actionExecutionDescription')}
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
            {t('filtersPage.form.testFilter')}
          </button>

          <div className="flex items-center space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50"
            >
              {t('filtersPage.form.cancel')}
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
                  <span className="ml-2">{t('filtersPage.form.saving')}</span>
                </>
              ) : (
                <>
                  <Save className="mr-2 h-4 w-4" />
                  {isEditing ? t('filtersPage.form.edit') : t('filtersPage.form.create')}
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
