import { Navigate } from 'react-router-dom'
import { useAuthStore } from '../store/auth'
import { Result, Button } from 'antd'

export default function AdminGuard({ children }: { children: React.ReactNode }) {
  const { user, isAuthenticated } = useAuthStore()

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />
  }

  if (user?.role !== 3) {
    return (
      <Result
        status="403"
        title="403"
        subTitle="抱歉，您没有访问此页面的权限。仅管理员可访问。"
        extra={
          <Button type="primary" onClick={() => window.location.href = '/home'}>
            返回首页
          </Button>
        }
      />
    )
  }

  return <>{children}</>
}
