import { useState, useRef, useEffect } from 'react'
import { Input, Button, Avatar, Spin, Empty, Card, Popconfirm, message, Select, Tag, Tooltip } from 'antd'
import { SendOutlined, RobotOutlined, UserOutlined, ClearOutlined, HistoryOutlined, DeleteOutlined, ThunderboltOutlined } from '@ant-design/icons'
import { useParams, useNavigate, useSearchParams, useLocation } from 'react-router-dom'
import dayjs from 'dayjs'
import clsx from 'clsx'
import { conversationAPI } from '../services/api'
import { useAgentWebSocket } from '../hooks/useAgentWebSocket'
import { getGameNameById, AVAILABLE_GAMES } from '../utils/constants'
import type { ChatMessage } from '../types'

const { TextArea } = Input

// localStorage key：用于在未携带 URL 参数时恢复最近一次游戏选择
const LAST_GAME_ID_KEY = 'chat-last-gameId'
const LAST_GAME_NAME_KEY = 'chat-last-gameName'

export default function Chat() {
  const { conversationId } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams, setSearchParams] = useSearchParams()

  const [conversations, setConversations] = useState<any[]>([])
  const [currentConversationId, setCurrentConversationId] = useState<number | null>(
    conversationId ? parseInt(conversationId) : null
  )
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [inputValue, setInputValue] = useState('')
  const [loading, setLoading] = useState(false)
  const [sending, setSending] = useState(false)
  const [streamMode, setStreamMode] = useState(true)  // 流式输出开关
  const messagesEndRef = useRef<HTMLDivElement>(null)
  const [clearPopconfirmOpen, setClearPopconfirmOpen] = useState(false)
  const [deletePopconfirmId, setDeletePopconfirmId] = useState<number | null>(null)
  const detailLoadedRef = useRef<Set<number>>(new Set())

  // 与后端 t_game 表 ID 对齐：1=CS2, 2=PUBG, 3=原神, 4=王者荣耀
  // 优先级：URL searchParams > localStorage 最近游戏 > 默认 CS2
  const [currentGameId, setCurrentGameId] = useState<number>(() => {
    const urlGameId = searchParams.get('gameId')
    if (urlGameId) return parseInt(urlGameId)
    const saved = localStorage.getItem(LAST_GAME_ID_KEY)
    return saved ? parseInt(saved) : 1
  })
  const [currentGameName, setCurrentGameName] = useState<string>(() => {
    return searchParams.get('gameName') || localStorage.getItem(LAST_GAME_NAME_KEY) || 'CS2'
  })

  // WebSocket 流式通信
  const { connect, disconnect, sendStream, isConnected, status, lastError } = useAgentWebSocket()

  // 监听从 KnowledgeDetail 页面传来的问题（通过 navigate state）
  useEffect(() => {
    const state = location.state as { question?: string; gameId?: number; gameName?: string } | null
    if (state?.question) {
      setInputValue(state.question)
      if (state.gameId) {
        setCurrentGameId(state.gameId)
        setCurrentGameName(state.gameName || getGameNameById(state.gameId))
      }
    }
  }, [location.state])

  // 监听 URL 参数变化（searchParams 是单一来源）
  useEffect(() => {
    const urlGameId = searchParams.get('gameId')
    const urlGameName = searchParams.get('gameName')
    if (urlGameId) {
      const gid = parseInt(urlGameId)
      const name = urlGameName || getGameNameById(gid)
      setCurrentGameId(gid)
      setCurrentGameName(name)
      localStorage.setItem(LAST_GAME_ID_KEY, String(gid))
      localStorage.setItem(LAST_GAME_NAME_KEY, name)
    }
  }, [searchParams])

  // 监听 URL conversationId 变化，同步当前对话
  useEffect(() => {
    if (conversationId) {
      const id = parseInt(conversationId)
      setCurrentConversationId(id)
    } else {
      setCurrentConversationId(null)
      setMessages([])
      detailLoadedRef.current.clear()
    }
  }, [conversationId])

  // 初始加载：对话列表 + WebSocket
  useEffect(() => {
    loadConversations()
    connect()
    return () => disconnect()
  }, [])

  // 当前对话变化时：加载详情（修正 gameId/gameName）并加载历史消息
  useEffect(() => {
    if (currentConversationId) {
      loadConversationDetail(currentConversationId)
      loadMessages(currentConversationId)
    } else {
      setMessages([])
      setLoading(false)
    }
  }, [currentConversationId])

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages])

  // 加载对话详情，用于刷新/从左侧列表进入时把游戏标签和数据库对齐
  const loadConversationDetail = async (convId: number) => {
    if (detailLoadedRef.current.has(convId)) return
    try {
      const res = await conversationAPI.getDetail(convId)
      const conv = res.data
      if (conv?.gameId) {
        const gid = conv.gameId
        const name = conv.gameName || getGameNameById(gid)
        // 将真实 gameId/gameName 同步到 URL，避免刷新后标签丢失或变成默认 CS2
        setSearchParams(
          { gameId: String(gid), gameName: name },
          { replace: true }
        )
        localStorage.setItem(LAST_GAME_ID_KEY, String(gid))
        localStorage.setItem(LAST_GAME_NAME_KEY, name)
        detailLoadedRef.current.add(convId)
      }
    } catch (error) {
      console.error('加载对话详情失败', error)
    }
  }

  const loadConversations = async () => {
    try {
      const res = await conversationAPI.list({ size: 50 })
      const pageData = res.data
      if (pageData) {
        setConversations(pageData.content || [])
      }
    } catch (error) {
      console.error('加载对话列表失败', error)
    }
  }

  const loadMessages = async (convId: number) => {
    setLoading(true)
    try {
      const res = await conversationAPI.getHistory(convId, 0, 100)
      const messagesList = res.data || []
      // 后端按时间倒序返回，前端按正序展示
      setMessages([...messagesList].reverse())
    } catch (error) {
      console.error('加载消息失败', error)
      message.error('加载历史消息失败')
      setMessages([])
    } finally {
      setLoading(false)
    }
  }

  const handleSend = async () => {
    if (!inputValue.trim() || sending) return

    let convId = currentConversationId

    // 如果没有当前对话，先创建
    if (!convId) {
      try {
        const res = await conversationAPI.create({
          gameId: currentGameId,
          gameName: currentGameName,
          title: inputValue.substring(0, 50),
        })
        convId = res.data.id
        setCurrentConversationId(convId)
        // 导航到带 gameId/gameName 的 URL，确保刷新后标签和对话状态不丢失
        navigate(
          `/chat/${convId}?gameId=${currentGameId}&gameName=${encodeURIComponent(currentGameName)}`
        )
        loadConversations()
      } catch (error) {
        console.error('创建对话失败', error)
        message.error('创建对话失败')
        return
      }
    }

    const userMessage = inputValue
    setInputValue('')
    setSending(true)

    // 添加用户消息
    const userMsgId = Date.now()
    setMessages((prev) => [
      ...prev,
      {
        id: userMsgId,
        role: 1,
        content: userMessage,
        createdAt: new Date().toISOString(),
      },
    ])

    if (streamMode) {
      // ===== 流式模式：通过WebSocket发送 =====
      const aiMsgId = Date.now() + 1
      let accumulatedContent = ''

      // 添加占位AI消息
      setMessages((prev) => [
        ...prev,
        {
          id: aiMsgId,
          role: 2,
          content: '正在思考...',
          createdAt: new Date().toISOString(),
        },
      ])

      sendStream(convId, userMessage, {
        onStart: (responseId) => {
          console.log('[Stream] 开始:', responseId)
          // 开始思考时清空占位符
          setMessages((prev) =>
            prev.map((msg) =>
              msg.id === aiMsgId ? { ...msg, content: '' } : msg
            )
          )
        },
        onChunk: (content) => {
          // 实时追加每个token，实现打字机效果
          accumulatedContent += content
          setMessages((prev) =>
            prev.map((msg) =>
              msg.id === aiMsgId
                ? { ...msg, content: accumulatedContent }
                : msg
            )
          )
        },
        onComplete: (data) => {
          const finalContent = data?.content || accumulatedContent || '抱歉，无法生成回复'
          setMessages((prev) =>
            prev.map((msg) =>
              msg.id === aiMsgId
                ? {
                    ...msg,
                    content: finalContent,
                    reasoning: data?.reasoning,
                  }
                : msg
            )
          )
          setSending(false)
          loadConversations()
        },
        onError: (error) => {
          console.error('[Stream] 错误:', error)
          setMessages((prev) =>
            prev.map((msg) =>
              msg.id === aiMsgId
                ? { ...msg, content: accumulatedContent || `[流式响应失败] ${error || '请重试'}` }
                : msg
            )
          )
          setSending(false)
        },
      })
    } else {
      // ===== 普通模式：REST API =====
      try {
        const res = await conversationAPI.sendMessage({
          conversationId: convId,
          content: userMessage,
        })

        const aiMsg = res.data
        setMessages((prev) => [
          ...prev,
          {
            id: Date.now() + 1,
            role: 2,
            content: aiMsg.content || '抱歉，无法生成回复',
            reasoning: aiMsg.reasoning,
            createdAt: new Date().toISOString(),
          },
        ])
      } catch (error) {
        console.error('发送消息失败', error)
        message.error('发送消息失败')
      } finally {
        setSending(false)
      }
    }
  }

  const handleKeyPress = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault()
      handleSend()
    }
  }

  const startNewChat = () => {
    setCurrentConversationId(null)
    setMessages([])
    detailLoadedRef.current.clear()
    // 保留当前游戏选择，并清除 URL 中的 conversationId
    navigate(`/chat?gameId=${currentGameId}&gameName=${encodeURIComponent(currentGameName)}`)
  }

  const clearCurrentHistory = async () => {
    setClearPopconfirmOpen(false)
    if (!currentConversationId) {
      message.warning('请先选择一个对话')
      return
    }
    try {
      await conversationAPI.clearHistory(currentConversationId)
      setMessages([])
      message.success('对话历史已清除')
      loadConversations()
    } catch (error) {
      console.error('清除历史失败', error)
      message.error('清除历史失败')
    }
  }

  const deleteConversation = async (convId: number) => {
    setDeletePopconfirmId(null)
    try {
      await conversationAPI.delete(convId)
      message.success('对话已删除')
      if (currentConversationId === convId) {
        startNewChat()
      }
      loadConversations()
    } catch (error) {
      console.error('删除对话失败', error)
      message.error('删除对话失败')
    }
  }

  const switchToConversation = (conv: any) => {
    const gid = conv.gameId || 1
    const name = conv.gameName || getGameNameById(gid)
    setCurrentConversationId(conv.id)
    // 同步 URL 参数，确保刷新后标签和对话状态不丢失
    navigate(`/chat/${conv.id}?gameId=${gid}&gameName=${encodeURIComponent(name)}`)
  }

  return (
    <div className="flex h-full">
      {/* 左侧对话列表 */}
      <div className="w-64 border-r bg-white p-4 overflow-y-auto">
        <Button
          type="primary"
          icon={<RobotOutlined />}
          block
          className="mb-4"
          onClick={startNewChat}
        >
          新建对话
        </Button>

        <div className="space-y-2">
          {conversations.map((conv) => (
            <div key={conv.id} className="relative group">
              <Card
                size="small"
                className={clsx(
                  'cursor-pointer transition-all',
                  currentConversationId === conv.id && 'bg-blue-50 border-blue-400'
                )}
                onClick={() => switchToConversation(conv)}
              >
                <div className="font-medium truncate pr-6">{conv.title}</div>
                <div className="text-xs text-gray-400 truncate">{conv.gameName}</div>
                <div className="text-xs text-gray-300 mt-1">
                  {conv.updatedAt ? dayjs(conv.updatedAt).format('MM-DD HH:mm') : ''}
                </div>
              </Card>
              <Popconfirm
                title="确定删除这个对话吗？"
                open={deletePopconfirmId === conv.id}
                onOpenChange={(open) => setDeletePopconfirmId(open ? conv.id : null)}
                onConfirm={() => deleteConversation(conv.id)}
                okText="删除"
                cancelText="取消"
              >
                <DeleteOutlined
                  className="absolute top-2 right-2 text-gray-300 hover:text-red-500 cursor-pointer opacity-0 group-hover:opacity-100 transition-opacity"
                  onClick={(e) => e.stopPropagation()}
                />
              </Popconfirm>
            </div>
          ))}
        </div>
      </div>

      {/* 右侧聊天区域 */}
      <div className="flex-1 flex flex-col">
        {/* 聊天顶部操作栏 */}
        <div className="px-4 py-2 border-b bg-gray-50 flex items-center justify-between">
          <div className="flex items-center gap-3">
            {currentConversationId ? (
              <span className="text-sm text-gray-500">
                对话 #{currentConversationId}
              </span>
            ) : (
              <span className="text-sm text-gray-400">新对话</span>
            )}
            <Tag color="blue" className="text-xs">
              {currentGameName}
            </Tag>
          </div>
          <div className="flex items-center gap-2">
            <Tooltip
              title={
                isConnected
                  ? '流式模式 (WebSocket已连接)'
                  : `流式模式 (WebSocket未连接${lastError ? '：' + lastError : ''})`
              }
            >
              <Tag
                color={streamMode ? (isConnected ? 'green' : status === 'error' ? 'red' : 'orange') : 'default'}
                className="cursor-pointer select-none"
                onClick={() => setStreamMode(!streamMode)}
              >
                <ThunderboltOutlined className="mr-1" />
                {streamMode ? '流式' : '普通'}
                {isConnected ? '' : status === 'connecting' ? '…' : '!'}
              </Tag>
            </Tooltip>
            {!currentConversationId && (
              <Select
                size="small"
                value={currentGameId}
                onChange={(val) => {
                  setCurrentGameId(val)
                  setCurrentGameName(getGameNameById(val))
                }}
                style={{ width: 120 }}
                options={AVAILABLE_GAMES.map(g => ({ value: g.id, label: g.name }))}
              />
            )}
            <Popconfirm
              title="确定清除当前对话的所有消息吗？"
              open={clearPopconfirmOpen}
              onOpenChange={setClearPopconfirmOpen}
              onConfirm={clearCurrentHistory}
              okText="确定"
              cancelText="取消"
            >
              {currentConversationId && (
                <Button
                  size="small"
                  icon={<ClearOutlined />}
                  danger
                  type="text"
                >
                  清除历史
                </Button>
              )}
            </Popconfirm>
          </div>
        </div>

        {/* 消息列表 */}
        <div className="flex-1 overflow-y-auto p-4 space-y-4">
          {loading ? (
            <div className="flex justify-center items-center h-full">
              <Spin size="large" />
            </div>
          ) : messages.length === 0 ? (
            <Empty
              image={<HistoryOutlined style={{ fontSize: 64, color: '#ccc' }} />}
              description="开始新对话吧！"
              className="flex flex-col justify-center items-center h-full"
            />
          ) : (
            messages.map((msg) => (
              <div
                key={msg.id}
                className={clsx('flex gap-3 message-enter', msg.role === 1 && 'flex-row-reverse')}
              >
                <Avatar
                  icon={msg.role === 1 ? <UserOutlined /> : <RobotOutlined />}
                  className={msg.role === 1 ? 'bg-blue-500' : 'bg-green-500'}
                />
                <div
                  className={clsx(
                    'max-w-[70%] rounded-lg p-3',
                    msg.role === 1 ? 'bg-blue-500 text-white' : 'bg-gray-100 text-gray-800'
                  )}
                >
                  <div className="whitespace-pre-wrap">{msg.content}</div>
                  {msg.reasoning && msg.role === 2 && (
                    <div className="mt-2 text-xs text-gray-400 border-t pt-2">
                      思考过程: {msg.reasoning}
                    </div>
                  )}
                  <div className="text-xs opacity-60 mt-1">
                    {msg.createdAt ? dayjs(msg.createdAt).format('HH:mm:ss') : ''}
                  </div>
                </div>
              </div>
            ))
          )}
          <div ref={messagesEndRef} />
        </div>

        {/* 输入区域 */}
        <div className="border-t bg-white p-4">
          <div className="flex gap-2">
            <TextArea
              value={inputValue}
              onChange={(e) => setInputValue(e.target.value)}
              onKeyPress={handleKeyPress}
              placeholder="输入消息... (Enter 发送, Shift+Enter 换行)"
              autoSize={{ minRows: 1, maxRows: 4 }}
              disabled={sending}
              className="flex-1"
            />
            <Button
              type="primary"
              icon={<SendOutlined />}
              onClick={handleSend}
              loading={sending}
              disabled={!inputValue.trim()}
            >
              发送
            </Button>
          </div>
        </div>
      </div>
    </div>
  )
}
