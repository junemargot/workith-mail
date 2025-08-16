import React from 'react';
import { FilterCondition, FilterMetadata } from '../../types/filter';

interface ConditionBuilderProps {
  condition: FilterCondition;
  metadata: FilterMetadata;
  onChange: (condition: FilterCondition) => void;
}

const ConditionBuilder: React.FC<ConditionBuilderProps> = ({
  condition,
  metadata,
  onChange,
}) => {
  const handleChange = (field: keyof FilterCondition, value: any) => {
    onChange({
      ...condition,
      [field]: value,
    });
  };

  // 조건 타입에 따라 사용 가능한 연산자 필터링
  const getAvailableOperators = (conditionType: string) => {
    switch (conditionType) {
      case 'SIZE':
        return metadata.operators.filter(op => 
          ['GREATER_THAN', 'LESS_THAN', 'EQUALS'].includes(op.value)
        );
      case 'HAS_ATTACHMENT':
        return metadata.operators.filter(op => 
          ['EXISTS'].includes(op.value)
        );
      case 'IMPORTANCE':
        return metadata.operators.filter(op => 
          ['EQUALS', 'NOT_EQUALS'].includes(op.value)
        );
      default:
        return metadata.operators.filter(op => 
          !['GREATER_THAN', 'LESS_THAN'].includes(op.value)
        );
    }
  };

  // 조건 타입에 따라 값 입력 필드 렌더링
  const renderValueInput = () => {
    const conditionType = condition.conditionType;

    if (!conditionType) return null;

    // 첨부파일 유무는 값이 필요 없음
    if (conditionType === 'HAS_ATTACHMENT') {
      return null;
    }

    // 중요도는 선택 박스
    if (conditionType === 'IMPORTANCE') {
      return (
        <select
          value={condition.value || ''}
          onChange={(e) => handleChange('value', e.target.value)}
          className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
        >
          <option value="">선택하세요</option>
          <option value="LOW">낮음</option>
          <option value="NORMAL">보통</option>
          <option value="HIGH">높음</option>
        </select>
      );
    }

    // 메일 크기는 숫자 입력
    if (conditionType === 'SIZE') {
      return (
        <div className="flex items-center space-x-2">
          <input
            type="number"
            value={condition.value || ''}
            onChange={(e) => handleChange('value', e.target.value)}
            className="flex-1 px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
            placeholder="크기 (바이트)"
            min="0"
          />
          <span className="text-sm text-gray-500">바이트</span>
        </div>
      );
    }

    // 나머지는 텍스트 입력
    const placeholder = getPlaceholderForConditionType(conditionType);
    
    return (
      <input
        type="text"
        value={condition.value || ''}
        onChange={(e) => handleChange('value', e.target.value)}
        className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
        placeholder={placeholder}
      />
    );
  };

  const getPlaceholderForConditionType = (conditionType: string) => {
    switch (conditionType) {
      case 'FROM':
        return '예: example@company.com';
      case 'TO':
      case 'CC':
      case 'BCC':
        return '예: user@domain.com';
      case 'SUBJECT':
        return '예: 회의, 긴급';
      case 'BODY':
        return '예: 프로젝트, 보고서';
      case 'ATTACHMENT':
        return '예: .pdf, .doc, report';
      default:
        return '값을 입력하세요';
    }
  };

  // 정규식이나 대소문자 구분 옵션이 필요한지 확인
  const showAdvancedOptions = () => {
    const textConditions = ['FROM', 'TO', 'CC', 'BCC', 'SUBJECT', 'BODY', 'ATTACHMENT'];
    return textConditions.includes(condition.conditionType);
  };

  const availableOperators = getAvailableOperators(condition.conditionType);

  return (
    <div className="space-y-3">
      {/* 조건 타입 선택 */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">
            조건 대상
          </label>
          <select
            value={condition.conditionType}
            onChange={(e) => {
              handleChange('conditionType', e.target.value);
              handleChange('operator', ''); // 연산자 초기화
              handleChange('value', ''); // 값 초기화
            }}
            className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
          >
            <option value="">선택하세요</option>
            {metadata.conditionTypes.map(type => (
              <option key={type.value} value={type.value}>
                {type.label}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">
            조건
          </label>
          <select
            value={condition.operator}
            onChange={(e) => handleChange('operator', e.target.value)}
            disabled={!condition.conditionType}
            className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500 disabled:bg-gray-100"
          >
            <option value="">선택하세요</option>
            {availableOperators.map(operator => (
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
          <label className="block text-sm font-medium text-gray-700 mb-1">
            값
          </label>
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
                className="h-4 w-4 text-blue-600 border-gray-300 rounded focus:ring-blue-500"
              />
              <span className="ml-2 text-sm text-gray-700">대소문자 구분</span>
            </label>

            <label className="flex items-center">
              <input
                type="checkbox"
                checked={condition.isRegex || false}
                onChange={(e) => handleChange('isRegex', e.target.checked)}
                className="h-4 w-4 text-blue-600 border-gray-300 rounded focus:ring-blue-500"
              />
              <span className="ml-2 text-sm text-gray-700">정규식 사용</span>
            </label>
          </div>

          {condition.isRegex && (
            <div className="text-xs text-gray-500 bg-yellow-50 border border-yellow-200 rounded p-2">
              <strong>정규식 팁:</strong>
              <ul className="mt-1 space-y-1">
                <li>• <code>.*@company\.com</code> : company.com 도메인의 모든 이메일</li>
                <li>• <code>^긴급.*</code> : "긴급"으로 시작하는 제목</li>
                <li>• <code>(회의|미팅)</code> : "회의" 또는 "미팅"이 포함된 경우</li>
              </ul>
            </div>
          )}
        </div>
      )}

      {/* 조건 설명 */}
      {condition.conditionType && condition.operator && (
        <div className="text-xs text-gray-500 bg-gray-50 border border-gray-200 rounded p-2">
          <strong>이 조건은:</strong> {getConditionDescription()}
        </div>
      )}
    </div>
  );

  function getConditionDescription() {
    const typeLabel = metadata.conditionTypes.find(t => t.value === condition.conditionType)?.label || condition.conditionType;
    const operatorLabel = metadata.operators.find(o => o.value === condition.operator)?.label || condition.operator;
    
    if (condition.conditionType === 'HAS_ATTACHMENT') {
      return `첨부파일이 ${condition.operator === 'EXISTS' ? '있는' : '없는'} 메일`;
    }

    if (!condition.value) {
      return `${typeLabel}가 ${operatorLabel} 조건인 메일`;
    }

    return `${typeLabel}가 "${condition.value}"를 ${operatorLabel} 메일`;
  }
};

export default ConditionBuilder;