import { useRef, useCallback, useState } from 'react'

export interface StreamCallbacks {
  onStart?: (responseId: string) => void
  onChunk?: (content: string) => void
  onComplete?: (data: any) => void
  onError?: (error: string) => void
}

type ConnectionStatus = 'idle' | 'connecting' | 'connected' | 'error' | 'closed'

export function useAgentWebSocket() {
  const wsRef = useRef<WebSocket | null>(null)
  const callbacksRef = useRef<StreamCallbacks>({})
  const [isConnected, setIsConnected] = useState(false)
  const [status, setStatus] = useState<ConnectionStatus>('idle')
  const [lastError, setLastError] = useState<string | null>(null)
  const reconnectTimer = useRef<number | null>(null)
  const heartbeatTimer = useRef<number | null>(null)
  const reconnectAttempts = useRef(0)
  const MAX_RECONNECT_ATTEMPTS = 5

  const clearTimers = useCallback(() => {
    if (reconnectTimer.current) {
      clearTimeout(reconnectTimer.current)
      reconnectTimer.current = null
    }
    if (heartbeatTimer.current) {
      clearInterval(heartbeatTimer.current)
      heartbeatTimer.current = null
    }
  }, [])

  const startHeartbeat = useCallback(() => {
    heartbeatTimer.current = window.setInterval(() => {
      if (wsRef.current?.readyState === WebSocket.OPEN) {
        wsRef.current.send(JSON.stringify({ action: 'ping' }))
      }
    }, 30000)
  }, [])

  const connect = useCallback(() => {
    const token = localStorage.getItem('accessToken')
    if (!token) {
      setStatus('error')
      setLastError('未登录，无法建立WebSocket连接')
      return
    }

    // 避免重复连接
    if (wsRef.current?.readyState === WebSocket.CONNECTING || wsRef.current?.readyState === WebSocket.OPEN) {
      return
    }

    clearTimers()
    setStatus('connecting')
    setLastError(null)

    // 开发环境走 Vite 代理 /ws，生产环境使用当前 host
    const isDev = import.meta.env.DEV
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    const host = window.location.host || 'localhost:3000'
    const wsUrl = isDev
      ? `${protocol}//${host}/ws/agent?token=${encodeURIComponent(token)}`
      : `${import.meta.env.VITE_WS_URL || `${protocol}//${host}`}/ws/agent?token=${encodeURIComponent(token)}`

    console.log('[WS] 正在连接:', wsUrl.replace(/token=[^&]*/, 'token=***'))

    try {
      const ws = new WebSocket(wsUrl)
      wsRef.current = ws

      ws.onopen = () => {
        console.log('[WS] 连接已建立')
        setIsConnected(true)
        setStatus('connected')
        setLastError(null)
        reconnectAttempts.current = 0
        startHeartbeat()
      }

      ws.onmessage = (event) => {
        try {
          const msg = JSON.parse(event.data)
          switch (msg.type) {
            case 'start':
              callbacksRef.current.onStart?.(msg.responseId)
              break
            case 'chunk':
              callbacksRef.current.onChunk?.(msg.content)
              break
            case 'complete':
              callbacksRef.current.onComplete?.(msg.data)
              // 单次请求完成后可继续复用连接，不断开
              break
            case 'error':
              callbacksRef.current.onError?.(msg.message || '未知错误')
              break
            case 'pong':
              // 心跳响应
              break
          }
        } catch (e) {
          console.error('[WS] 消息解析失败', e)
        }
      }

      ws.onclose = (e) => {
        console.log('[WS] 连接关闭:', e.code, e.reason)
        setIsConnected(false)
        wsRef.current = null
        clearTimers()

        // 非正常关闭且未超限则自动重连
        if (e.code !== 1000 && e.code !== 1001 && reconnectAttempts.current < MAX_RECONNECT_ATTEMPTS) {
          reconnectAttempts.current += 1
          const delay = Math.min(3000 * reconnectAttempts.current, 15000)
          setStatus('error')
          setLastError(`连接已断开，${delay / 1000}秒后尝试第${reconnectAttempts.current}次重连`)
          reconnectTimer.current = window.setTimeout(() => {
            console.log('[WS] 尝试重连...')
            connect()
          }, delay)
        } else {
          setStatus('closed')
        }
      }

      ws.onerror = (e) => {
        console.error('[WS] 连接错误', e)
        setStatus('error')
        setLastError('WebSocket连接错误，请检查后端服务是否启动')
      }
    } catch (e: any) {
      console.error('[WS] 创建连接失败', e)
      setStatus('error')
      setLastError(e?.message || '创建WebSocket失败')
    }
  }, [clearTimers, startHeartbeat])

  const disconnect = useCallback(() => {
    clearTimers()
    reconnectAttempts.current = MAX_RECONNECT_ATTEMPTS // 阻止自动重连
    if (wsRef.current) {
      wsRef.current.close(1000, '用户主动断开')
      wsRef.current = null
    }
    setIsConnected(false)
    setStatus('closed')
    setLastError(null)
  }, [clearTimers])

  const sendStream = useCallback(
    (conversationId: number, message: string, callbacks: StreamCallbacks) => {
      callbacksRef.current = callbacks

      const doSend = () => {
        wsRef.current?.send(
          JSON.stringify({
            action: 'stream',
            conversationId,
            message,
          })
        )
      }

      if (!wsRef.current || wsRef.current.readyState !== WebSocket.OPEN) {
        connect()
        const checkAndSend = setInterval(() => {
          if (wsRef.current?.readyState === WebSocket.OPEN) {
            clearInterval(checkAndSend)
            doSend()
          }
        }, 100)

        setTimeout(() => {
          clearInterval(checkAndSend)
          if (wsRef.current?.readyState !== WebSocket.OPEN) {
            callbacks.onError?.('WebSocket连接超时，请刷新页面后重试')
          }
        }, 5000)
        return
      }

      doSend()
    },
    [connect]
  )

  const sendPing = useCallback(() => {
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({ action: 'ping' }))
    }
  }, [])

  return { connect, disconnect, sendStream, sendPing, isConnected, status, lastError }
}
