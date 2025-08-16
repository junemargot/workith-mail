import { AlertCircle, CheckCircle, Play, X, XCircle } from 'lucide-react'
import type React from 'react'
import { useEffect, useState } from 'react'
import { filterApi } from '../../services/filterApi'
import { FilterTestRequest, type FilterTestResult } from '../../types/filter'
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
  const [selectedMessageId, setSelectedMessageId] = useState<string>('')
  const [testResult, setTestResult] = useState<FilterTestResult | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleTest = async () => {
    if (!selectedMessageId) {
      setError('테스트할 메시지를 선택해주세요.')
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
      setError(err instanceof Error ? err.message : '테스트 중 오류가 발생했습니다.')
    } finally {
      setLoading(false)
    }
  }

  const getSelectedMessage = () => {
    return MOCK_MESSAGES.find((m) => m.id === selectedMessageId)
  }

  const formatDate = (dateString: string) => {
    const date = new Date(dateString)
    return date.toLocaleString('ko-KR')
  }

  return (
    <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
      <div className="bg-white rounded-lg shadow-xl max-w-4xl w-full max-h-[90vh] overflow-hidden">
        {/* 헤더 */}
        <div className="flex items-center justify-between p-6 border-b border-gray-200">
          <h2 className="text-lg font-medium text-gray-900">필터 테스트</h2>
          <button onClick={onClose} className="text-gray-400 hover:text-gray-600">
            <X className="h-6 w-6" />
          </button>
        </div>

        {/* 내용 */}
        <div className="p-6 overflow-y-auto max-h-[calc(90vh-150px)]">
          <div className="space-y-6">
            {/* 메시지 선택 */}
            <div>
              <h3 className="text-md font-medium text-gray-900 mb-3">테스트할 메시지 선택</h3>
              <div className="space-y-3">
                {MOCK_MESSAGES.map((message) => (
                  <label
                    key={message.id}
                    className={`
                      block p-4 border rounded-lg cursor-pointer transition-colors
                      ${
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
                      <div className="flex-1 min-w-0">
                        <div className="flex items-center space-x-2 mb-2">
                          <h4 className="text-sm font-medium text-gray-900 truncate">
                            {message.subject}
                          </h4>
                          {message.hasAttachments && (
                            <span className="inline-flex items-center px-2 py-1 rounded-full text-xs font-medium bg-gray-100 text-gray-800">
                              📎 첨부
                            </span>
                          )}
                          <span
                            className={`
                            inline-flex items-center px-2 py-1 rounded-full text-xs font-medium
                            ${
                              message.importance === 'HIGH'
                                ? 'bg-red-100 text-red-800'
                                : message.importance === 'LOW'
                                  ? 'bg-gray-100 text-gray-800'
                                  : 'bg-blue-100 text-blue-800'
                            }
                          `}
                          >
                            {message.importance === 'HIGH'
                              ? '높음'
                              : message.importance === 'LOW'
                                ? '낮음'
                                : '보통'}
                          </span>
                        </div>
                        <div className="text-sm text-gray-600 mb-1">
                          <strong>발신자:</strong> {message.fromName} ({message.fromAddress})
                        </div>
                        <div className="text-xs text-gray-500 truncate">{message.bodyText}</div>
                        <div className="text-xs text-gray-400 mt-2">
                          {formatDate(message.receivedAt)}
                        </div>
                      </div>
                      {selectedMessageId === message.id && (
                        <CheckCircle className="h-5 w-5 text-blue-600 flex-shrink-0" />
                      )}
                    </div>
                  </label>
                ))}
              </div>
            </div>

            {/* 선택된 메시지 상세 정보 */}
            {selectedMessageId && (
              <div className="bg-gray-50 rounded-lg p-4">
                <h4 className="text-sm font-medium text-gray-900 mb-3">선택된 메시지 상세 정보</h4>
                {(() => {
                  const message = getSelectedMessage()
                  if (!message) return null

                  return (
                    <div className="grid grid-cols-2 gap-4 text-xs">
                      <div>
                        <span className="font-medium text-gray-700">제목:</span>
                        <div className="mt-1 text-gray-600">{message.subject}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">발신자:</span>
                        <div className="mt-1 text-gray-600">{message.fromAddress}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">수신자:</span>
                        <div className="mt-1 text-gray-600">{message.toAddresses.join(', ')}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">중요도:</span>
                        <div className="mt-1 text-gray-600">{message.importance}</div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">첨부파일:</span>
                        <div className="mt-1 text-gray-600">
                          {message.hasAttachments ? '있음' : '없음'}
                        </div>
                      </div>
                      <div>
                        <span className="font-medium text-gray-700">수신일시:</span>
                        <div className="mt-1 text-gray-600">{formatDate(message.receivedAt)}</div>
                      </div>
                      <div className="col-span-2">
                        <span className="font-medium text-gray-700">본문:</span>
                        <div className="mt-1 text-gray-600">{message.bodyText}</div>
                      </div>
                    </div>
                  )
                })()}
              </div>
            )}

            {/* 오류 메시지 */}
            {error && (
              <div className="bg-red-50 border border-red-200 rounded-md p-4">
                <div className="flex items-center">
                  <XCircle className="h-5 w-5 text-red-400 mr-2" />
                  <div className="text-sm text-red-700">{error}</div>
                </div>
              </div>
            )}

            {/* 테스트 결과 */}
            {testResult && (
              <div className="bg-white border border-gray-200 rounded-lg p-4">
                <h4 className="text-md font-medium text-gray-900 mb-3">테스트 결과</h4>

                <div
                  className={`
                  flex items-center p-4 rounded-lg mb-4
                  ${
                    testResult.matched
                      ? 'bg-green-50 border border-green-200'
                      : 'bg-yellow-50 border border-yellow-200'
                  }
                `}
                >
                  {testResult.matched ? (
                    <CheckCircle className="h-6 w-6 text-green-600 mr-3" />
                  ) : (
                    <AlertCircle className="h-6 w-6 text-yellow-600 mr-3" />
                  )}
                  <div>
                    <div className="font-medium">
                      {testResult.matched ? '필터 조건에 일치함' : '필터 조건에 일치하지 않음'}
                    </div>
                    <div className="text-sm text-gray-600 mt-1">{testResult.reason}</div>
                  </div>
                </div>

                {/* 일치한 조건들 */}
                {testResult.matchedConditions.length > 0 && (
                  <div className="mb-4">
                    <h5 className="text-sm font-medium text-gray-900 mb-2">일치한 조건:</h5>
                    <ul className="space-y-1">
                      {testResult.matchedConditions.map((condition, index) => (
                        <li key={index} className="flex items-center text-sm text-green-600">
                          <CheckCircle className="h-4 w-4 mr-2" />
                          {condition}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}

                {/* 적용될 액션들 */}
                {testResult.appliedActions.length > 0 && (
                  <div>
                    <h5 className="text-sm font-medium text-gray-900 mb-2">적용될 액션:</h5>
                    <ul className="space-y-1">
                      {testResult.appliedActions.map((action, index) => (
                        <li key={index} className="flex items-center text-sm text-blue-600">
                          <Play className="h-4 w-4 mr-2" />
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
        <div className="flex items-center justify-end p-6 border-t border-gray-200 bg-gray-50 space-x-3">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 border border-gray-300 rounded-md shadow-sm text-sm font-medium text-gray-700 bg-white hover:bg-gray-50"
          >
            닫기
          </button>
          <button
            type="button"
            onClick={handleTest}
            disabled={!selectedMessageId || loading}
            className="inline-flex items-center px-4 py-2 border border-transparent rounded-md shadow-sm text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-50"
          >
            {loading ? (
              <>
                <LoadingSpinner />
                <span className="ml-2">테스트 중...</span>
              </>
            ) : (
              <>
                <Play className="h-4 w-4 mr-2" />
                테스트 실행
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  )
}

export default FilterTest
