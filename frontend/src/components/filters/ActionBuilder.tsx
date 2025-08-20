import { Folder, Forward, Mail, Reply, Star, Tag, Trash } from 'lucide-react'
import type React from 'react'
import { useTranslation } from 'react-i18next'
import type { FilterAction, FilterMetadata } from '../../types/filter'

interface ActionBuilderProps {
  action: FilterAction
  metadata: FilterMetadata
  onChange: (action: FilterAction) => void
}



const ActionBuilder: React.FC<ActionBuilderProps> = ({ action, metadata, onChange }) => {
  const { t } = useTranslation()
  
  // 동적으로 메일함 목록 생성
  const predefinedMailboxes = [
    { id: '1', name: t('mailbox.inbox'), type: 'INBOX' },
    { id: '2', name: t('mailbox.important'), type: 'CUSTOM' },
    { id: '3', name: t('mailbox.work'), type: 'CUSTOM' },
    { id: '4', name: t('mailbox.personal'), type: 'CUSTOM' },
    { id: '5', name: t('mailbox.spam'), type: 'CUSTOM' },
  ]
  
  const handleChange = (field: keyof FilterAction, value: string | number | boolean) => {
    onChange({
      ...action,
      [field]: value,
    })
  }

  // 액션 타입에 따라 값 입력 필드 렌더링
  const renderValueInput = () => {
    const actionType = action.actionType

    if (!actionType) return null

    switch (actionType) {
      case 'MOVE_TO_FOLDER':
        return (
          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.actionBuilder.targetMailbox')}</label>
            <select
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
            >
              <option value="">{t('filtersPage.actionBuilder.selectMailbox')}</option>
              {predefinedMailboxes.map((mailbox) => (
                <option key={mailbox.id} value={mailbox.id}>
                  <Folder className="mr-1 inline h-4 w-4" />
                  {mailbox.name}
                </option>
              ))}
            </select>
          </div>
        )

      case 'ADD_LABEL':
        return (
          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.actionBuilder.labelName')}</label>
            <div className="space-y-2">
              <input
                type="text"
                value={action.actionValue || ''}
                onChange={(e) => handleChange('actionValue', e.target.value)}
                className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                placeholder={t('filtersPage.actionBuilder.placeholders.enterLabel')}
              />
              <div className="flex flex-wrap gap-2">
                {[t('filtersPage.actionBuilder.labels.important'), t('filtersPage.actionBuilder.labels.work'), t('filtersPage.actionBuilder.labels.personal'), t('filtersPage.actionBuilder.labels.project'), t('filtersPage.actionBuilder.labels.urgent'), t('filtersPage.actionBuilder.labels.meeting')].map((label) => (
                  <button
                    key={label}
                    type="button"
                    onClick={() => handleChange('actionValue', label)}
                    className="inline-flex items-center rounded-full bg-blue-100 px-2 py-1 font-medium text-blue-800 text-xs hover:bg-blue-200"
                  >
                    <Tag className="mr-1 h-3 w-3" />
                    {label}
                  </button>
                ))}
              </div>
            </div>
          </div>
        )

      case 'FORWARD':
        return (
          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">
              {t('filtersPage.actionBuilder.placeholders.forwardTo')}
            </label>
            <input
              type="email"
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
              placeholder="예: admin@company.com"
            />
          </div>
        )

      case 'AUTO_REPLY':
        return (
          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.actionBuilder.autoReplyMessage')}</label>
            <textarea
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
              rows={3}
              placeholder={t('filtersPage.actionBuilder.placeholders.enterAutoReplyMessage')}
            />
            <div className="mt-2 space-y-1">
              <button
                type="button"
                onClick={() =>
                  handleChange(
                    'actionValue',
                    t('filtersPage.actionBuilder.autoReplyTemplates.awayMessage')
                  )
                }
                className="text-blue-600 text-xs hover:text-blue-800"
              >
                {t('filtersPage.actionBuilder.useAwayMessageTemplate')}
              </button>
            </div>
          </div>
        )

      // 값이 필요 없는 액션들
      case 'MARK_READ':
      case 'MARK_STARRED':
      case 'DELETE':
      case 'MARK_SPAM':
      case 'SKIP_INBOX':
        return null

      default:
        return (
          <div>
            <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.actionBuilder.value')}</label>
            <input
              type="text"
              value={action.actionValue || ''}
              onChange={(e) => handleChange('actionValue', e.target.value)}
              className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
              placeholder={t('filtersPage.actionBuilder.placeholders.enterValue')}
            />
          </div>
        )
    }
  }

  // 액션 아이콘 렌더링
  const getActionIcon = (actionType: string) => {
    switch (actionType) {
      case 'MOVE_TO_FOLDER':
        return <Folder className="h-4 w-4" />
      case 'ADD_LABEL':
        return <Tag className="h-4 w-4" />
      case 'MARK_READ':
        return <Mail className="h-4 w-4" />
      case 'MARK_STARRED':
        return <Star className="h-4 w-4" />
      case 'DELETE':
      case 'MARK_SPAM':
        return <Trash className="h-4 w-4" />
      case 'FORWARD':
        return <Forward className="h-4 w-4" />
      case 'AUTO_REPLY':
        return <Reply className="h-4 w-4" />
      default:
        return null
    }
  }

  return (
    <div className="space-y-3">
      {/* 액션 타입 선택 */}
      <div>
        <label className="mb-1 block font-medium text-gray-700 text-sm">{t('filtersPage.actionBuilder.actionType')}</label>
        <select
          value={action.actionType}
          onChange={(e) => {
            handleChange('actionType', e.target.value)
            handleChange('actionValue', '') // 값 초기화
          }}
          className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
        >
          <option value="">{t('filtersPage.actionBuilder.selectActionType')}</option>
          {metadata.actionTypes.map((type) => (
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
        <div className="rounded border border-gray-200 bg-gray-50 p-2 text-gray-500 text-xs">
          <div className="flex items-center space-x-2">
            {getActionIcon(action.actionType)}
            <strong>{t('filtersPage.actionBuilder.thisActionIs')}:</strong>
          </div>
          <div className="mt-1">{getActionDescription()}</div>
        </div>
      )}

      {/* 경고 메시지 */}
      {(action.actionType === 'DELETE' || action.actionType === 'MARK_SPAM') && (
        <div className="rounded border border-red-200 bg-red-50 p-2 text-red-600 text-xs">
          <strong>{t('filtersPage.actionBuilder.warning')}:</strong> {t('filtersPage.actionBuilder.thisActionWill')}
          {action.actionType === 'DELETE' ? t('filtersPage.actionBuilder.delete') : t('filtersPage.actionBuilder.markAsSpam')}
          {t('filtersPage.actionBuilder.pleaseBeCareful')}
        </div>
      )}
    </div>
  )

  function getActionDescription() {
    const typeLabel =
      metadata.actionTypes.find((t) => t.value === action.actionType)?.label || action.actionType

    switch (action.actionType) {
      case 'MOVE_TO_FOLDER': {
        const mailboxName = predefinedMailboxes.find((m) => m.id === action.actionValue)?.name
        return `${t('filtersPage.actionBuilder.thisActionMoves')} ${mailboxName ? `"${mailboxName}" ${t('filtersPage.actionBuilder.mailbox')}` : t('filtersPage.actionBuilder.specifiedMailbox')}`
      }

      case 'ADD_LABEL':
        return `${t('filtersPage.actionBuilder.thisActionAdds')} ${action.actionValue ? `"${action.actionValue}"` : t('filtersPage.actionBuilder.specified')}`

      case 'FORWARD':
        return `${t('filtersPage.actionBuilder.thisActionForwards')} ${action.actionValue ? `"${action.actionValue}"` : t('filtersPage.actionBuilder.specifiedAddress')}`

      case 'AUTO_REPLY':
        return t('filtersPage.actionBuilder.thisActionSendsAutoReply')

      case 'MARK_READ':
        return t('filtersPage.actionBuilder.thisActionMarksAsRead')

      case 'MARK_STARRED':
        return t('filtersPage.actionBuilder.thisActionMarksAsStarred')

      case 'DELETE':
        return t('filtersPage.actionBuilder.thisActionMovesToTrash')

      case 'MARK_SPAM':
        return t('filtersPage.actionBuilder.thisActionMarksAsSpam')

      case 'SKIP_INBOX':
        return t('filtersPage.actionBuilder.thisActionSkipsInbox')

      default:
        return typeLabel
    }
  }
}

export default ActionBuilder
