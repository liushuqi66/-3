import axios from 'axios'

// 从统一类型文件重新导出所有类型，方便其他模块导入
export type {
  ApiResponse,
  User,
  UserPreferences,
  GameInfo,
  KnowledgeDocument,
  KnowledgeListData,
  PresetTagsData,
  ConversationDTO,
  ChatMessage,
  MessageResponse,
  DashboardStats,
  AdminDashboardStats,
  StreamCallbacks,
  ConnectionStatus,
} from '../types'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json',
  },
})

// 请求拦截器
apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

// 响应拦截器
apiClient.interceptors.response.use(
  (response) => {
    return response.data
  },
  async (error) => {
    const originalRequest = error.config

    // 如果是401错误且不是刷新token请求，则尝试刷新
    if (error.response?.status === 401 && !originalRequest._retry) {
      originalRequest._retry = true

      const refreshToken = localStorage.getItem('refreshToken')
      if (refreshToken) {
        try {
          const response = await axios.post(`${API_BASE_URL}/auth/refresh`, {
            refreshToken,
          })
          const { accessToken, refreshToken: newRefreshToken } = response.data.data
          localStorage.setItem('accessToken', accessToken)
          localStorage.setItem('refreshToken', newRefreshToken)
          originalRequest.headers.Authorization = `Bearer ${accessToken}`
          return apiClient(originalRequest)
        } catch (refreshError) {
          // 刷新失败，跳转登录
          localStorage.removeItem('accessToken')
          localStorage.removeItem('refreshToken')
          window.location.href = '/login'
          return Promise.reject(refreshError)
        }
      }
    }

    return Promise.reject(error)
  }
)

export default apiClient

// API函数
export const authAPI = {
  login: (data: { username: string; password: string; deviceId?: string }) =>
    apiClient.post('/auth/login', data),
  register: (data: { username: string; password: string; email: string; nickname?: string }) =>
    apiClient.post('/auth/register', data),
  refresh: (refreshToken: string) =>
    apiClient.post('/auth/refresh', { refreshToken }),
  logout: () => apiClient.post('/auth/logout'),
}

export const conversationAPI = {
  create: (data: { gameId: number; gameName: string; title?: string }) =>
    apiClient.post('/conversation', data),
  getDetail: (conversationId: number) =>
    apiClient.get(`/conversation/${conversationId}`),
  sendMessage: (data: { conversationId: number; content: string; stream?: boolean }) =>
    apiClient.post('/conversation/message', data),
  getHistory: (conversationId: number, page = 0, size = 20) =>
    apiClient.get(`/conversation/${conversationId}/history`, { params: { page, size } }),
  getContext: (conversationId: number) =>
    apiClient.get(`/conversation/${conversationId}/context`),
  clearHistory: (conversationId: number) =>
    apiClient.delete(`/conversation/${conversationId}/history`),
  list: (params?: { gameId?: number; page?: number; size?: number }) =>
    apiClient.get('/conversation', { params }),
  delete: (conversationId: number) =>
    apiClient.delete(`/conversation/${conversationId}`),
}

export const userAPI = {
  getProfile: () => apiClient.get('/user/profile'),
  updateProfile: (data: any) => apiClient.put('/user/profile', data),
  getPreferences: () => apiClient.get('/user/preferences'),
  updatePreferences: (data: any) => apiClient.put('/user/preferences', data),
  getFavoriteGames: () => apiClient.get('/user/favorites'),
  addFavoriteGame: (gameId: number) => apiClient.post('/user/favorites', { gameId }),
  removeFavoriteGame: (gameId: number) => apiClient.delete(`/user/favorites/${gameId}`),
  uploadAvatar: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return apiClient.post('/user/avatar', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },
}

export const gameAPI = {
  getInfo: (gameId: number) => apiClient.get(`/game/${gameId}`),
  getCharacter: (gameId: number, characterId: string) =>
    apiClient.get(`/game/${gameId}/characters/${characterId}`),
  search: (gameId: number, dataType: string, keyword: string) =>
    apiClient.get(`/game/${gameId}/search`, { params: { dataType, keyword } }),
  getLatestNews: (gameId: number, limit = 10) =>
    apiClient.get(`/game/${gameId}/news`, { params: { limit } }),
}

export const knowledgeAPI = {
  list: (params?: { gameId?: number; category?: string; keyword?: string; page?: number; size?: number }) =>
    apiClient.get('/knowledge', { params }),
  getDetail: (id: number, gameId?: number) =>
    apiClient.get(`/knowledge/${id}`, gameId ? { params: { gameId } } : undefined),
  getCategories: () =>
    apiClient.get('/knowledge/categories'),
  // 获取预设标签
  getPresetTags: (gameCategory?: string) =>
    apiClient.get('/knowledge/tags', { params: gameCategory ? { gameCategory } : undefined }),
  // 用户上传文档
  upload: (data: { gameId: number; title: string; content: string; category?: string; source?: string; tags?: string }) =>
    apiClient.post('/knowledge/upload', data),
  // 我的上传记录
  getMyUploads: (params?: { page?: number; size?: number }) =>
    apiClient.get('/knowledge/my-uploads', { params }),
}

export const dashboardAPI = {
  getStats: () => apiClient.get('/dashboard/stats') as Promise<ApiResponse<DashboardStats>>,
}

// ==================== 管理员 API ====================

export const adminAPI = {
  // 游戏管理
  listGames: () => apiClient.get('/admin/games'),
  getGame: (gameId: number) => apiClient.get(`/admin/game/${gameId}`),
  createGame: (data: { name: string; description?: string; category?: string; icon?: string; coverImage?: string; developer?: string; sortOrder?: number }) =>
    apiClient.post('/admin/game', data),
  updateGame: (gameId: number, data: any) => apiClient.put(`/admin/game/${gameId}`, data),
  deleteGame: (gameId: number) => apiClient.delete(`/admin/game/${gameId}`),
  toggleGameStatus: (gameId: number, status: number) => apiClient.put(`/admin/game/${gameId}/status`, { status }),

  // 知识库管理
  listKnowledge: (gameId: number) => apiClient.get(`/admin/game/${gameId}/knowledge`),
  addKnowledge: (gameId: number, data: { title: string; content: string; category?: string; source?: string; tags?: string }) =>
    apiClient.post(`/admin/game/${gameId}/knowledge`, data),
  updateKnowledge: (docId: number, data: any) => apiClient.put(`/admin/knowledge/${docId}`, data),
  deleteKnowledge: (docId: number) => apiClient.delete(`/admin/knowledge/${docId}`),

  // 文档审核
  listPendingReview: (gameId?: number) =>
    apiClient.get('/admin/knowledge/review', { params: gameId ? { gameId } : undefined }),
  approveDocument: (docId: number) =>
    apiClient.post(`/admin/knowledge/${docId}/approve`),
  rejectDocument: (docId: number, comment: string) =>
    apiClient.post(`/admin/knowledge/${docId}/reject`, { comment }),

  // 仪表盘
  getDashboard: () => apiClient.get('/admin/dashboard'),
}
