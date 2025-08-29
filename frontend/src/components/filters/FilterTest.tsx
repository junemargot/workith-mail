import { AlertCircle, CheckCircle, Play, X, XCircle } from 'lucide-react'
import type React from 'react'
import { useState } from 'react'
import { useFiltersTranslation } from '../../hooks/useTranslation'
import { filterApi } from '../../services/filterApi'
import type { FilterTestResult } from '../../types/filter'
import LoadingSpinner from '../ui/LoadingSpinner'

interface FilterTestProps {
  filterId: string
  onClose: () => void
}

// 임시 메시지 목록 (실제로는 API에서 가져와야 함)
const MOCK_MESSAGES = [
  {
    id: '1',
    subject: '프로젝트 보고서 제출',
    fromAddress: 'manager@company.com',
    fromName: '김팀장',
    bodyText: '이번 주 프로젝트 진행 상황 보고서를 제출해주세요.',
    toAddresses: ['user@company.com'],
    receivedAt: '2024-01-15T10:30:00Z',
    hasAttachments: false,
    importance: 'HIGH',
  },
  {
    id: '2',
    subject: '회의 일정 변경 안내',
    fromAddress: 'secretary@company.com',
    fromName: '이비서',
    bodyText: '오늘 오후 3시 회의가 4시로 변경되었습니다.',
    toAddresses: ['user@company.com'],
    receivedAt: '2024-01-15T09:15:00Z',
    hasAttachments: false,
    importance: 'NORMAL',
  },
  {
    id: '3',
    subject: 'Re: 급한 업무 요청',
    fromAddress: 'colleague@company.com',
    fromName: '박동료',
    bodyText: '요청하신 자료를 첨부파일로 보내드립니다.',
    toAddresses: ['user@company.com'],
    receivedAt: '2024-01-15T08:45:00Z',
    hasAttachments: true,
    importance: 'HIGH',
  },
  {
    id: '4',
    subject: '시스템 점검 안내',
    fromAddress: 'admin@company.com',
    fromName: '시스템관리자',
    bodyText: '이번 주말 시스템 점검이 예정되어 있습니다.',
    toAddresses: ['all@company.com'],
    receivedAt: '2024-01-14T17:30:00Z',
    hasAttachments: false,
    importance: 'LOW',
  },
  {
    id: '5',
    subject: '스팸 메일입니다',
    fromAddress: 'spam@suspicious.com',
    fromName: '광고발송',
    bodyText: '지금 클릭하면 큰 할인 혜택을 받을 수 있습니다!',
    toAddresses: ['user@company.com'],
    receivedAt: '2024-01-14T16:20:00Z',
    hasAttachments: false,
    importance: 'NORMAL',
  },
]

const FilterTest: React.FC<FilterTestProps> = ({ filterId, onClose }) => {
  const { t: tFilters, i18n } = useFiltersTranslation()
  const [selectedMessageId, setSelectedMessageId] = useState<string>('')
  const [testResult, setTestResult] = useState<FilterTestResult | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleTest = async () => {
    if (!selectedMessageId) {
      setError(tFilters('filterTest.selectMessage'))
      return
    }

    try {
      setLoading(true)
      setError(null)

      const result = await filterApi.testFilter(filterId, {
        messageId: selectedMessageId,
      })

      setTestResult(result)
    } catch (err) {
      setError(err instanceof Error ? err.message : tFilters('filterTest.testErrorGeneric'))
    } finally {
      setLoading(false)
    }
  }

  const getSelectedMessage = () => {
    return MOCK_MESSAGES.find((m) => m.id === selectedMessageId)
  }

  const formatDate = (dateString: string) => {
    const date = new Date(dateString)
    const currentLocale = i18n.language === 'ko' ? 'ko-KR' : 'en-US'
    return date.toLocaleString(currentLocale)
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50 p-4">
      <div className="max-h-[90vh] w-full max-w-4xl overflow-hidden rounded-lg bg-white shadow-xl">
        {/* 헤더 */}
        <div className="flex items-center justify-between border-gray-200 border-b p-6">
          <h2 className="font-medium text-gray-900 text-lg">{tFilters('filterTest.title')}</h2>
          <button type="button" onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <X className="h-6 w-6" />
          </button>
        </div>

        {/* 내용 */}
        <div className="max-h-[calc(90vh-150px)] overflow-y-auto p-6">
          <div className="space-y-6">
            {/* 메시지 선택 */}
            <div>
              <h3 className="mb-3 font-medium text-gray-900 text-md">{tFilters('filterTest.testEmail')}</h3>
              <div className="space-y-3">
                {MOCK_MESSAGES.map((message) => (
                  <label
                    key={message.id}
                    className={`block cursor-pointer rounded-lg border p-4 transition-colors ${
                      selectedMessageId === message.id
                        ? 'border-blue-500 bg-blue-50'
                        : 'border-gray-200 hover:border-gray-300'
                    }
                    `}
                  >
                    <input
                      type="radio"
                      name="message"
                      value={message.id}
                      checked={selectedMessageId === message.id}
                      onChange={(e) => setSelectedMessageId(e.target.value)}
                      className="sr-only"
                    />
                    <div className="flex items-start justify-between">
                      <div className="min-w-0 flex-1">
                        <div className="mb-2 flex items-center space-x-2">
                          <h4 className="truncate font-medium text-gray-900 text-sm">
                            {message.subject}
                          </h4>
                          {message.hasAttachments && (
                            <span className="inline-flex items-center rounded-full bg-gray-100 px-2 py-1 font-medium text-gray-800 text-xs">
                              📎 첨부
                            </span>
                          )}
                          <span
                            className={`inline-flex items-center rounded-full px-2 py-1 font-medium text-xs ${
                              message.importance === 'HIGH'
                                ? 'bg-red-100 text-red-800'
                                : message.importance === 'LOW'
                                  ? 'bg-gray-100 text-gray-800'
                                  : 'bg-blue-100 text-blue-800'
                            }
                          `}
                          >
                            {message.importance === 'HIGH'
                              ? tFilters('filterTest.importance.high')
                              : message.importance === 'LOW'
                                ? tFilters('filterTest.importance.low')
                                : tFilters('filterTest.importance.normal')}
                          </span>
                        </div>
                        <div className="mb-1 text-gray-600 text-sm">
                          <strong>{tFilters('filterTest.from')}:</strong> {message.fromName} ({message.fromAddress})
                        </div>
                        <div className="truncate text-gray-500 text-xs">{message.bodyText}</div>
                        <div className="mt-2 text-gray-400 text-xs">
                          {formatDate(message.receivedAt)}
                        </div>
                      </div>
                      {selectedMessageId === message.id && (
                        <CheckCircle className="h-5 w-5 flex-shrink-0 text-blue-600" />
                      )}
                    </div>
                  </label>
                ))}
              </div>
            </div>

            {/* 선택된 메시지 상세 정보 */}
            {selectedMessageId && (
              <div className="rounded-lg bg-gray-50 p-4">
                <h4 className="mb-3 font-medium text-gray-900 text-sm">{tFilters('filterTest.testEmail')}</h4>
                {(() => {
                  const message = getSelectedMessage()
                  if (!message) return null

                  return (
                    <div className="grid grid-cols-2 gap-4 text-xs">
                      <div>
                        <span className="font-medium text-gray-700">{tFilters('filterTest.subject')}:</span>
                        <div className="mt-1 text-gray-600">{message.subject}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">{tFilters('filterTest.from')}:</span>
                        <div className="mt-1 text-gray-600">{message.fromAddress}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">{tFilters('filterTest.to')}:</span>
                        <div className="mt-1 text-gray-600">{message.toAddresses.join(', ')}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">{tFilters('filterTest.importance')}:</span>
                        <div className="mt-1 text-gray-600">{message.importance}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">{tFilters('filterTest.hasAttachment')}:</span>
                        <div className="mt-1 text-gray-600">
                          {message.hasAttachments ? tFilters('filterTest.hasAttachment.yes') : tFilters('filterTest.hasAttachment.no')}
                        </div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">{tFilters('filterTest.receivedAt')}:</span>
                        <div className="mt-1 text-gray-600">{formatDate(message.receivedAt)}</div>
                      </div>
                      <div className="col-span-2">
                        <span className="font-medium text-gray-700">{tFilters('filterTest.body')}:</span>
                        <div className="mt-1 text-gray-600">{message.bodyText}</div>
                      </div>
                    </div>
                  )
                })()}
              </div>
            )}

            {/* 오류 메시지 */}
            {error && (
              <div className="rounded-md border border-red-200 bg-red-50 p-4">
                <div className="flex items-center">
                  <XCircle className="mr-2 h-5 w-5 text-red-400" />
                  <div className="text-red-700 text-sm">{error}</div>
                </div>
              </div>
            )}

            {/* 테스트 결과 */}
            {testResult && (
              <div className="rounded-lg border border-gray-200 bg-white p-4">
                <h4 className="mb-3 font-medium text-gray-900 text-md">{tFilters('filterTest.testResults')}</h4>

                <div
                  className={`mb-4 flex items-center rounded-lg p-4 ${
                    testResult.matched
                      ? 'border border-green-200 bg-green-50'
                      : 'border border-yellow-200 bg-yellow-50'
                  }
                `}
                >
                  {testResult.matched ? (
                    <CheckCircle className="mr-3 h-6 w-6 text-green-600" />
                  ) : (
                    <AlertCircle className="mr-3 h-6 w-6 text-yellow-600" />
                  )}
                  <div>
                    <div className="font-medium">
                      {testResult.matched ? tFilters('filterTest.matched') : tFilters('filterTest.notMatched')}
                    </div>
                    <div className="mt-1 text-gray-600 text-sm">{testResult.reason}</div>
                  </div>
                </div>

                {/* 일치한 조건들 */}
                {testResult.matchedConditions.length > 0 && (
                  <div className="mb-4">
                    <h5 className="mb-2 font-medium text-gray-900 text-sm">{tFilters('filterTest.conditionsMatched')}:</h5>
                    <ul className="space-y-1">
                      {testResult.matchedConditions.map((condition, index) => (
                        <li
                          key={`matched-condition-${condition}-${index}`}
                          className="flex items-center text-green-600 text-sm"
                        >
                          <CheckCircle className="mr-2 h-4 w-4" />
                          {condition}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}

                {/* 적용될 액션들 */}
                {testResult.appliedActions.length > 0 && (
                  <div>
                    <h5 className="mb-2 font-medium text-gray-900 text-sm">{tFilters('filterTest.actionsApplied')}:</h5>
                    <ul className="space-y-1">
                      {testResult.appliedActions.map((action, index) => (
                        <li
                          key={`applied-action-${action}-${index}`}
                          className="flex items-center text-blue-600 text-sm"
                        >
                          <Play className="mr-2 h-4 w-4" />
                          {action}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>

        {/* 푸터 */}
        <div className="flex items-center justify-end space-x-3 border-gray-200 border-t bg-gray-50 p-6">
          <button
            type="button"
            onClick={onClose}
            className="rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50"
          >
            {tFilters('filterTest.close')}
          </button>
          <button
            type="button"
            onClick={handleTest}
            disabled={!selectedMessageId || loading}
            className="inline-flex items-center rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white shadow-sm hover:bg-blue-700 disabled:opacity-50"
          >
            {loading ? (
              <>
                <LoadingSpinner />
                <span className="ml-2">{tFilters('filterTest.running')}</span>
              </>
            ) : (
              <>
                <Play className="mr-2 h-4 w-4" />
                {tFilters('filterTest.runTest')}
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  )
}

export default FilterTest
