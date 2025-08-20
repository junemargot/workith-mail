import type React from 'react'
import { useTranslation } from 'react-i18next'
import type { FilterCondition, FilterMetadata } from '../../types/filter'

interface ConditionBuilderProps {
  condition: FilterCondition
  metadata: FilterMetadata
  onChange: (condition: FilterCondition) => void
}

const ConditionBuilder: React.FC<ConditionBuilderProps> = ({ condition, metadata, onChange }) => {
  const { t } = useTranslation()
  
  const handleChange = (field: keyof FilterCondition, value: string | boolean) => {
    onChange({
      ...condition,
      [field]: value,
    })
  }

  // 조건 타입에 따라 사용 가능한 연산자 필터링
  const getAvailableOperators = (conditionType: string) => {
    switch (conditionType) {
      case 'SIZE':
        return metadata.operators.filter((op) =>
          ['GREATER_THAN', 'LESS_THAN', 'EQUALS'].includes(op.value)
        )
      case 'HAS_ATTACHMENT':
        return metadata.operators.filter((op) => ['EXISTS'].includes(op.value))
      case 'IMPORTANCE':
        return metadata.operators.filter((op) => ['EQUALS', 'NOT_EQUALS'].includes(op.value))
      default:
        return metadata.operators.filter((op) => !['GREATER_THAN', 'LESS_THAN'].includes(op.value))
    }
  }

  // 조건 타입에 따라 값 입력 필드 렌더링
  const renderValueInput = () => {
    const conditionType = condition.conditionType

    if (!conditionType) return null

    // 첨부파일 유무는 값이 필요 없음
    if (conditionType === 'HAS_ATTACHMENT') {
      return null
    }

    // 중요도는 선택 박스
    if (conditionType === 'IMPORTANCE') {
      return (
        <select
          value={condition.value || ''}
          onChange={(e) => handleChange('value', e.target.value)}
          className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
        >
          <option value="">{t('filtersPage.conditionBuilder.selectImportance')}</option>
          <option value="LOW">{t('filtersPage.conditionBuilder.importance.low')}</option>
          <option value="NORMAL">{t('filtersPage.conditionBuilder.importance.normal')}</option>
          <option value="HIGH">{t('filtersPage.conditionBuilder.importance.high')}</option>
        </select>
      )
    }

    // 메일 크기는 숫자 입력
    if (conditionType === 'SIZE') {
      return (
        <div className="flex items-center space-x-2">
          <input
            type="number"
            value={condition.value || ''}
            onChange={(e) => handleChange('value', e.target.value)}
            className="flex-1 rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
            placeholder={t('filtersPage.conditionBuilder.placeholders.size')}
            min="0"
          />
          <span className="text-gray-500 text-sm">{t('filtersPage.conditionBuilder.sizeUnit')}</span>
        </div>
      )
    }

    // 나머지는 텍스트 입력
    const placeholder = getPlaceholderForConditionType(conditionType)

    return (
      <input
        type="text"
        value={condition.value || ''}
        onChange={(e) => handleChange('value', e.target.value)}
        className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
        placeholder={placeholder}
      />
    )
  }

  const getPlaceholderForConditionType = (conditionType: string) => {
    switch (conditionType) {
      case 'FROM':
        return t('filtersPage.conditionBuilder.placeholders.from')
      case 'TO':
      case 'CC':
      case 'BCC':
        return t('filtersPage.conditionBuilder.placeholders.to')
      case 'SUBJECT':
        return t('filtersPage.conditionBuilder.placeholders.subject')
      case 'BODY':
        return t('filtersPage.conditionBuilder.placeholders.body')
      default:
        return ''
    }
  }

  // 정규식이나 대소문자 구분 옵션이 필요한지 확인
  const showAdvancedOptions = () => {
    const textConditions = ['FROM', 'TO', 'CC', 'BCC', 'SUBJECT', 'BODY', 'ATTACHMENT']
    return textConditions.includes(condition.conditionType)
  }

  const availableOperators = getAvailableOperators(condition.conditionType)

  return (
    <div className="space-y-3">
      {/* 조건 타입 선택 */}
      <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
        <div>
          <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.conditionBuilder.selectCondition')}</label>
          <select
            value={condition.conditionType}
            onChange={(e) => {
              handleChange('conditionType', e.target.value)
              handleChange('operator', '') // 연산자 초기화
              handleChange('value', '') // 값 초기화
            }}
            className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
          >
            <option value="">{t('filtersPage.conditionBuilder.selectCondition')}</option>
            {metadata.conditionTypes.map((type) => (
              <option key={type.value} value={type.value}>
                {type.label}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.conditionBuilder.selectOperator')}</label>
          <select
            value={condition.operator}
            onChange={(e) => handleChange('operator', e.target.value)}
            disabled={!condition.conditionType}
            className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500 disabled:bg-gray-100"
          >
            <option value="">{t('filtersPage.conditionBuilder.selectOperator')}</option>
            {availableOperators.map((operator) => (
              <option key={operator.value} value={operator.value}>
                {operator.label}
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* 값 입력 */}
      {condition.conditionType && condition.operator && (
        <div>
          <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.conditionBuilder.value')}</label>
          {renderValueInput()}
        </div>
      )}

      {/* 고급 옵션 */}
      {showAdvancedOptions() && condition.conditionType && (
        <div className="space-y-2">
          <div className="flex items-center space-x-4">
            <label className="flex items-center">
              <input
                type="checkbox"
                checked={condition.caseSensitive || false}
                onChange={(e) => handleChange('caseSensitive', e.target.checked)}
                className="h-4 w-4 rounded border-gray-300 text-blue-600 focus:ring-blue-500"
              />
              <span className="ml-2 text-gray-700 text-sm">{t('filtersPage.conditionBuilder.caseSensitive')}</span>
            </label>

            <label className="flex items-center">
              <input
                type="checkbox"
                checked={condition.isRegex || false}
                onChange={(e) => handleChange('isRegex', e.target.checked)}
                className="h-4 w-4 rounded border-gray-300 text-blue-600 focus:ring-blue-500"
              />
              <span className="ml-2 text-gray-700 text-sm">{t('filtersPage.conditionBuilder.useRegex')}</span>
            </label>
          </div>

          {condition.isRegex && (
            <div className="rounded border border-yellow-200 bg-yellow-50 p-2 text-gray-500 text-xs">
              <strong>{t('filtersPage.conditionBuilder.regexTips.title')}</strong>
              <ul className="mt-1 space-y-1">
                <li>
                  <code>.*@company\.com</code> : {t('filtersPage.conditionBuilder.regexTips.example1')}
                </li>
                <li>
                  <code>^긴급.*</code> : {t('filtersPage.conditionBuilder.regexTips.example2')}
                </li>
                <li>
                  <code>(회의|미팅)</code> : {t('filtersPage.conditionBuilder.regexTips.example3')}
                </li>
              </ul>
            </div>
          )}
        </div>
      )}

      {/* 조건 설명 */}
      {condition.conditionType && condition.operator && (
        <div className="rounded border border-gray-200 bg-gray-50 p-2 text-gray-500 text-xs">
          <strong>{t('filtersPage.conditionBuilder.conditionDescription.title')}</strong> {getConditionDescription()}
        </div>
      )}
    </div>
  )

  function getConditionDescription() {
    const typeLabel =
      metadata.conditionTypes.find((t) => t.value === condition.conditionType)?.label ||
      condition.conditionType
    const operatorLabel =
      metadata.operators.find((o) => o.value === condition.operator)?.label || condition.operator

    if (condition.conditionType === 'HAS_ATTACHMENT') {
      return t('filtersPage.conditionBuilder.conditionDescription.hasAttachment', {
        exists: condition.operator === 'EXISTS' 
          ? t('filtersPage.conditionBuilder.conditionDescription.hasAttachmentExists')
          : t('filtersPage.conditionBuilder.conditionDescription.hasAttachmentNotExists')
      })
    }

    if (!condition.value) {
      return t('filtersPage.conditionBuilder.conditionDescription.generalCondition', {
        type: typeLabel,
        operator: operatorLabel
      })
    }

    return t('filtersPage.conditionBuilder.conditionDescription.valueCondition', {
      type: typeLabel,
      operator: operatorLabel,
      value: condition.value
    })
  }
}

export default ConditionBuilder
