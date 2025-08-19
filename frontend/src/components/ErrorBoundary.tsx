import { Component, type ErrorInfo, type ReactNode } from 'react'

interface Props {
  children: ReactNode
  fallback?: ReactNode
}

interface State {
  hasError: boolean
  error: Error | null
  errorInfo: ErrorInfo | null
}

class ErrorBoundary extends Component<Props, State> {
  constructor(props: Props) {
    super(props)
    this.state = {
      hasError: false,
      error: null,
      errorInfo: null,
    }
  }

  static getDerivedStateFromError(error: Error): State {
    return {
      hasError: true,
      error,
      errorInfo: null,
    }
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('ErrorBoundary caught an error:', error, errorInfo)
    this.setState({
      error,
      errorInfo,
    })
  }

  handleReset = () => {
    this.setState({
      hasError: false,
      error: null,
      errorInfo: null,
    })
    // 페이지 새로고침
    window.location.href = '/'
  }

  render() {
    if (this.state.hasError) {
      if (this.props.fallback) {
        return this.props.fallback
      }

      return (
        <div className="flex min-h-screen items-center justify-center bg-gray-50 px-4">
          <div className="w-full max-w-md rounded-lg bg-white p-8 shadow-xl">
            <div className="text-center">
              {/* Error Icon */}
              <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-red-100">
                <svg
                  className="h-10 w-10 text-red-600"
                  fill="none"
                  viewBox="0 0 24 24"
                  stroke="currentColor"
                  aria-label="Error icon"
                >
                  <title>Error icon</title>
                  <path
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    strokeWidth={2}
                    d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"
                  />
                </svg>
              </div>

              <h1 className="mb-2 font-bold text-2xl text-gray-900">문제가 발생했습니다</h1>

              <p className="mb-6 text-gray-600">
                예기치 않은 오류가 발생했습니다. 불편을 드려 죄송합니다.
              </p>

              {/* Error Details (개발 환경에서만 표시) */}
              {(import.meta as { env?: { MODE?: string } }).env?.MODE === 'development' &&
                this.state.error && (
                  <div className="mb-6 text-left">
                    <details className="rounded-lg bg-gray-100 p-4">
                      <summary className="cursor-pointer font-medium text-gray-700 text-sm">
                        오류 상세 정보
                      </summary>
                      <div className="mt-2 text-gray-600 text-xs">
                        <p className="mb-2 font-mono">{this.state.error.toString()}</p>
                        {this.state.errorInfo && (
                          <pre className="overflow-x-auto">
                            {this.state.errorInfo.componentStack}
                          </pre>
                        )}
                      </div>
                    </details>
                  </div>
                )}

              {/* Action Buttons */}
              <div className="space-y-3">
                <button
                  type="button"
                  onClick={this.handleReset}
                  className="flex w-full justify-center rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white shadow-sm hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
                >
                  홈으로 돌아가기
                </button>

                <button
                  type="button"
                  onClick={() => window.location.reload()}
                  className="flex w-full justify-center rounded-md border border-gray-300 bg-white px-4 py-2 font-medium text-gray-700 text-sm shadow-sm hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
                >
                  페이지 새로고침
                </button>
              </div>

              {/* Support Link */}
              <p className="mt-6 text-gray-500 text-xs">
                계속해서 문제가 발생하면{' '}
                <a href="mailto:support@workith.com" className="text-blue-600 hover:text-blue-500">
                  지원팀에 문의
                </a>
                해주세요.
              </p>
            </div>
          </div>
        </div>
      )
    }

    return this.props.children
  }
}

export default ErrorBoundary
