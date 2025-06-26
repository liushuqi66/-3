import { Component, ErrorInfo, ReactNode } from 'react'
import { Button, Result } from 'antd'

interface Props {
  children: ReactNode
  fallback?: ReactNode
}

interface State {
  hasError: boolean
  error: Error | null
  errorInfo: ErrorInfo | null
}

export class ErrorBoundary extends Component<Props, State> {
  public state: State = {
    hasError: false,
    error: null,
    errorInfo: null,
  }

  public static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error, errorInfo: null }
  }

  public componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('ErrorBoundary 捕获到错误:', error, errorInfo)
    this.setState({ errorInfo })
  }

  private handleRetry = () => {
    this.setState({ hasError: false, error: null, errorInfo: null })
  }

  public render() {
    if (this.state.hasError) {
      if (this.props.fallback) {
        return this.props.fallback
      }

      const { error, errorInfo } = this.state
      const stack = error?.stack || ''
      const componentStack = errorInfo?.componentStack || ''
      const details = [stack, '\n组件栈:', componentStack].join('\n')

      return (
        <div className="min-h-screen flex items-center justify-center bg-gray-50 p-4">
          <Result
            status="error"
            title="页面出错了"
            subTitle={error?.message || '发生了未知错误，请刷新页面重试'}
            extra={[
              <Button type="primary" key="retry" onClick={this.handleRetry}>
                重试
              </Button>,
              <Button key="refresh" onClick={() => window.location.reload()}>
                刷新页面
              </Button>,
            ]}
          >
            <div className="text-left">
              <p className="font-medium text-gray-700 mb-2">错误详情（请复制给开发者）：</p>
              <pre className="bg-gray-100 p-3 rounded text-xs text-gray-700 whitespace-pre-wrap max-h-96 overflow-auto">
                {details}
              </pre>
            </div>
          </Result>
        </div>
      )
    }

    return this.props.children
  }
}
