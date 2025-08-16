import React, { useState, useEffect } from 'react';
import { FilterAction, FilterMetadata } from '../../types/filter';
import { Folder, Tag, Mail, Star, Trash, Forward, Reply } from 'lucide-react';

interface ActionBuilderProps {
  action: FilterAction;
  metadata: FilterMetadata;
  onChange: (action: FilterAction) => void;
}

// 임시 메일함 목록 (실제로는 API에서 가져와야 함)
const MOCK_MAILBOXES = [
  { id: '1', name: '받은메일함', type: 'INBOX' },
  { id: '2', name: '중요', type: 'CUSTOM' },
  { id: '3', name: '업무', type: 'CUSTOM' },
  { id: '4', name: '개인', type: 'CUSTOM' },
  { id: '5', name: '스팸', type: 'CUSTOM' },
];

const ActionBuilder: React.FC<ActionBuilderProps> = ({
  action,
  metadata,
  onChange,
}) => {
  const [customLabel, setCustomLabel] = useState('');

  const handleChange = (field: keyof FilterAction, value: any) => {
    onChange({
      ...action,
      [field]: value,
    });
  };

  // 액션 타입에 따라 값 입력 필드 렌더링
  const renderValueInput = () => {
    const actionType = action.actionType;

    if (!actionType) return null;

    switch (actionType) {
      case 'MOVE_TO_FOLDER':
        return (
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              대상 메일함
            </label>
            <select
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
            >
              <option value="">메일함을 선택하세요</option>
              {MOCK_MAILBOXES.map(mailbox => (
                <option key={mailbox.id} value={mailbox.id}>
                  <Folder className="inline h-4 w-4 mr-1" />
                  {mailbox.name}
                </option>
              ))}
            </select>
          </div>
        );

      case 'ADD_LABEL':
        return (
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              라벨명
            </label>
            <div className="space-y-2">
              <input
                type="text"
                value={action.actionValue || ''}
                onChange={(e) => handleChange('actionValue', e.target.value)}
                className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
                placeholder="라벨명을 입력하세요"
              />
              <div className="flex flex-wrap gap-2">
                {['중요', '업무', '개인', '프로젝트', '긴급', '회의'].map(label => (
                  <button
                    key={label}
                    type="button"
                    onClick={() => handleChange('actionValue', label)}
                    className="inline-flex items-center px-2 py-1 rounded-full text-xs font-medium bg-blue-100 text-blue-800 hover:bg-blue-200"
                  >
                    <Tag className="h-3 w-3 mr-1" />
                    {label}
                  </button>
                ))}
              </div>
            </div>
          </div>
        );

      case 'FORWARD':
        return (
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              전달할 이메일 주소
            </label>
            <input
              type="email"
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
              placeholder="예: admin@company.com"
            />
          </div>
        );

      case 'AUTO_REPLY':
        return (
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              자동 답장 메시지
            </label>
            <textarea
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
              rows={3}
              placeholder="자동 답장으로 보낼 메시지를 입력하세요..."
            />
            <div className="mt-2 space-y-1">
              <button
                type="button"
                onClick={() => handleChange('actionValue', '현재 자리를 비우고 있습니다. 급한 용무는 전화로 연락 부탁드립니다.')}
                className="text-xs text-blue-600 hover:text-blue-800"
              >
                부재중 메시지 템플릿 사용
              </button>
            </div>
          </div>
        );

      // 값이 필요 없는 액션들
      case 'MARK_READ':
      case 'MARK_STARRED':
      case 'DELETE':
      case 'MARK_SPAM':
      case 'SKIP_INBOX':
        return null;

      default:
        return (
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              값
            </label>
            <input
              type="text"
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
              placeholder="값을 입력하세요"
            />
          </div>
        );
    }
  };

  // 액션 아이콘 렌더링
  const getActionIcon = (actionType: string) => {
    switch (actionType) {
      case 'MOVE_TO_FOLDER':
        return <Folder className="h-4 w-4" />;
      case 'ADD_LABEL':
        return <Tag className="h-4 w-4" />;
      case 'MARK_READ':
        return <Mail className="h-4 w-4" />;
      case 'MARK_STARRED':
        return <Star className="h-4 w-4" />;
      case 'DELETE':
      case 'MARK_SPAM':
        return <Trash className="h-4 w-4" />;
      case 'FORWARD':
        return <Forward className="h-4 w-4" />;
      case 'AUTO_REPLY':
        return <Reply className="h-4 w-4" />;
      default:
        return null;
    }
  };

  return (
    <div className="space-y-3">
      {/* 액션 타입 선택 */}
      <div>
        <label className="block text-sm font-medium text-gray-700 mb-1">
          액션 타입
        </label>
        <select
          value={action.actionType}
          onChange={(e) => {
            handleChange('actionType', e.target.value);
            handleChange('actionValue', ''); // 값 초기화
          }}
          className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
        >
          <option value="">선택하세요</option>
          {metadata.actionTypes.map(type => (
            <option key={type.value} value={type.value}>
              {type.label}
            </option>
          ))}
        </select>
      </div>

      {/* 값 입력 */}
      {action.actionType && renderValueInput()}

      {/* 액션 설명 */}
      {action.actionType && (
        <div className="text-xs text-gray-500 bg-gray-50 border border-gray-200 rounded p-2">
          <div className="flex items-center space-x-2">
            {getActionIcon(action.actionType)}
            <strong>이 액션은:</strong>
          </div>
          <div className="mt-1">{getActionDescription()}</div>
        </div>
      )}

      {/* 경고 메시지 */}
      {(action.actionType === 'DELETE' || action.actionType === 'MARK_SPAM') && (
        <div className="text-xs text-red-600 bg-red-50 border border-red-200 rounded p-2">
          <strong>주의:</strong> 이 액션은 메일을 {action.actionType === 'DELETE' ? '삭제' : '스팸으로 분류'}합니다. 
          신중하게 조건을 설정해주세요.
        </div>
      )}
    </div>
  );

  function getActionDescription() {
    const typeLabel = metadata.actionTypes.find(t => t.value === action.actionType)?.label || action.actionType;
    
    switch (action.actionType) {
      case 'MOVE_TO_FOLDER':
        const mailboxName = MOCK_MAILBOXES.find(m => m.id === action.actionValue)?.name;
        return `메일을 ${mailboxName ? `"${mailboxName}" 메일함` : '지정된 메일함'}으로 이동합니다.`;
      
      case 'ADD_LABEL':
        return `메일에 ${action.actionValue ? `"${action.actionValue}"` : '지정된'} 라벨을 추가합니다.`;
      
      case 'FORWARD':
        return `메일을 ${action.actionValue ? `"${action.actionValue}"` : '지정된 주소'}로 전달합니다.`;
      
      case 'AUTO_REPLY':
        return '발신자에게 자동 답장을 보냅니다.';
      
      case 'MARK_READ':
        return '메일을 읽음으로 표시합니다.';
      
      case 'MARK_STARRED':
        return '메일에 별표를 표시합니다.';
      
      case 'DELETE':
        return '메일을 휴지통으로 이동합니다.';
      
      case 'MARK_SPAM':
        return '메일을 스팸으로 분류합니다.';
      
      case 'SKIP_INBOX':
        return '메일이 받은메일함을 건너뛰고 아카이브됩니다.';
      
      default:
        return typeLabel;
    }
  }
};

export default ActionBuilder;