/**
 * 基于 @tanstack/react-query 的 API 数据获取 Hook
 * 提供缓存、自动重取、错误处理等能力
 */
import { useQuery, useMutation, useQueryClient, type UseQueryOptions } from '@tanstack/react-query'
import { dashboardAPI, conversationAPI, knowledgeAPI } from '../services/api'
import type {
  ApiResponse,
  DashboardStats,
  KnowledgeListData,
  ConversationDTO,
} from '../types'

// ==================== 查询键工厂 ====================

export const queryKeys = {
  dashboard: ['dashboard'] as const,
  conversations: (params?: Record<string, unknown>) => ['conversations', params] as const,
  knowledge: (params?: Record<string, unknown>) => ['knowledge', params] as const,
  knowledgeDetail: (id: number) => ['knowledge', id] as const,
  conversationMessages: (convId: number) => ['conversationMessages', convId] as const,
}

// ==================== Dashboard 查询 ====================

export function useDashboardQuery(options?: UseQueryOptions<DashboardStats>) {
  return useQuery<DashboardStats>({
    queryKey: queryKeys.dashboard,
    queryFn: async () => {
      const res = await dashboardAPI.getStats()
      if (res.code !== 200 || !res.data) throw new Error(res.message || '获取仪表盘数据失败')
      return res.data
    },
    staleTime: 60_000,    // 1分钟内不重新获取
    retry: 2,
    ...options,
  })
}

// ==================== 对话列表查询 ====================

export function useConversationsQuery(
  params?: { page?: number; size?: number; gameId?: number },
  options?: UseQueryOptions<ApiResponse<{ content: ConversationDTO[] }>>
) {
  return useQuery<ApiResponse<{ content: ConversationDTO[] }>>({
    queryKey: queryKeys.conversations(params),
    queryFn: () => conversationAPI.list(params ?? {}),
    staleTime: 30_000,
    retry: 1,
    ...options,
  })
}

// ==================== 知识库查询 ====================

export function useKnowledgeQuery(
  params?: { gameId?: number; category?: string; keyword?: string; page?: number; size?: number },
  options?: UseQueryOptions<ApiResponse<KnowledgeListData>>
) {
  return useQuery<ApiResponse<KnowledgeListData>>({
    queryKey: queryKeys.knowledge(params),
    queryFn: () => knowledgeAPI.list(params ?? {}),
    staleTime: 60_000,
    retry: 1,
    ...options,
  })
}

// ==================== 知识详情查询 ====================

export function useKnowledgeDetailQuery(
  docId: number,
  options?: UseQueryOptions<ApiResponse<unknown>>
) {
  return useQuery<ApiResponse<unknown>>({
    queryKey: queryKeys.knowledgeDetail(docId),
    queryFn: () => knowledgeAPI.getDetail(docId),
    staleTime: 5 * 60_000,
    retry: 1,
    ...options,
  })
}

// ==================== 知识上传 Mutation ====================

export function useUploadKnowledge() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (data: Record<string, unknown>) => knowledgeAPI.upload(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['knowledge'] })
    },
  })
}

// ==================== 对话消息历史查询 ====================

export function useConversationMessagesQuery(
  convId: number,
  options?: UseQueryOptions<ApiResponse<unknown[]>>
) {
  return useQuery<ApiResponse<unknown[]>>({
    queryKey: queryKeys.conversationMessages(convId),
    queryFn: () => conversationAPI.getHistory(convId, 0, 100),
    staleTime: 10_000,
    retry: 0,
    ...options,
  })
}
