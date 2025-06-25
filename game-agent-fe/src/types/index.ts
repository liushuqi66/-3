// ==================== 通用 API 响应 ====================
export interface ApiResponse<T> {
  code: number
  message: string
  data: T
  timestamp: string
}

// ==================== 用户相关 ====================
export interface User {
  id: number
  username: string
  email: string
  phone?: string
  nickname?: string
  avatar?: string
  bio?: string
  role: number       // 1=普通用户, 2=VIP, 3=管理员
  status: number
  createdAt: string
}

export interface UserPreferences {
  responseStyle?: string    // 简洁、详细、专业
  detailLevel?: number      // 1-5
  showReasoning?: boolean   // 显示思考过程
  streamOutput?: boolean    // 流式输出
  enableNotification?: boolean
  customSettings?: Record<string, unknown>
}

// ==================== 游戏相关 ====================
export interface GameInfo {
  id: number
  name: string
  description: string
  category: string
  icon: string
  coverImage: string
  developer: string
  status: number
  sortOrder: number
  createdAt: string
}

// ==================== 知识库相关 ====================
export interface KnowledgeDocument {
  id: number
  gameId: number
  title: string
  content: string
  category: string
  source: string
  url: string
  tags: string
  uploaderId?: number
  uploaderName?: string
  reviewStatus?: number  // 0=待审核, 1=已通过, 2=已驳回
  reviewComment?: string
  reviewedBy?: number
  reviewedAt?: string
  createdAt: string
  updatedAt: string
}

export interface KnowledgeListData {
  content: KnowledgeDocument[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface PresetTagsData {
  common: string[]
  gameTags: string[]
  allGameTags: Record<string, string[]>
}

// ==================== 对话相关 ====================
export interface ConversationDTO {
  id: number
  userId: number
  gameId: number
  gameName: string
  title: string
  summary?: string
  messageCount: number
  status: number
  createdAt: string
  updatedAt: string
  lastMessageAt: string
}

export interface ChatMessage {
  id: number
  conversationId?: number
  role: number       // 1=用户, 2=AI, 3=系统
  content: string
  reasoning?: string
  toolCalls?: string
  tokenCount?: number
  status?: number
  createdAt: string
}

export interface MessageResponse {
  id?: number
  conversationId?: number
  role: number
  roleName?: string
  content: string
  reasoning?: string
  toolCalls?: string
  tokenCount?: number
  status: number
  createdAt: string
  metadata?: Record<string, unknown>
}

// ==================== 仪表盘 ====================
export interface DashboardStats {
  conversationCount: number
  knowledgeCount: number
  aiResponseCount: number
  rating: number
}

export interface AdminDashboardStats {
  gameCount: number
  knowledgeCount: number
  userCount: number
  pendingReviewCount: number
}

// ==================== WebSocket 相关 ====================
export interface StreamCallbacks {
  onStart?: (responseId: string) => void
  onChunk?: (content: string) => void
  onComplete?: (data: unknown) => void
  onError?: (error: string) => void
}

export type ConnectionStatus = 'idle' | 'connecting' | 'connected' | 'error' | 'closed'
