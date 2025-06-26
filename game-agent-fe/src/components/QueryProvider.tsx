import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { type ReactNode } from 'react'

/** React Query 全局配置 */
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,  // 切换窗口不重新请求
      retry: 1,                     // 失败重试1次
      staleTime: 30_000,            // 30秒内认为数据新鲜
      gcTime: 5 * 60_000,           // 5分钟后清理缓存
    },
    mutations: {
      retry: 0,                     // 变更操作不重试
    },
  },
})

export function QueryProvider({ children }: { children: ReactNode }) {
  return (
    <QueryClientProvider client={queryClient}>
      {children}
    </QueryClientProvider>
  )
}
