import { useState, useEffect } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { Card, Spin, Tag, Button, Result, Divider, Typography } from 'antd'
import { ArrowLeftOutlined, FileTextOutlined, CalendarOutlined, TagOutlined, SendOutlined } from '@ant-design/icons'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import { knowledgeAPI } from '../services/api'
import { getGameNameById, CATEGORY_COLOR_MAP } from '../utils/constants'
import type { KnowledgeDocument } from '../types'

dayjs.locale('zh-cn')

const { Title, Paragraph } = Typography

export default function KnowledgeDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [doc, setDoc] = useState<KnowledgeDocument | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (id) {
      loadDocument(Number(id))
    }
  }, [id])

  const loadDocument = async (docId: number) => {
    setLoading(true)
    setError(null)
    try {
      const res = await knowledgeAPI.getDetail(docId)
      // API 返回 ApiResponse { code, message, data: KnowledgeDocument }
      if (res.code === 200 && res.data) {
        setDoc(res.data)
      } else {
        setError(res.message || '文档不存在或已被删除')
      }
    } catch {
      setError('文档不存在或已被删除')
    } finally {
      setLoading(false)
    }
  }

  const handleAskAI = () => {
    const question = doc?.title ? `我想了解：${doc.title}` : ''
    navigate('/chat', {
      state: {
        question,
        gameId: doc?.gameId,
        gameName: doc?.gameId ? getGameNameById(doc.gameId) : undefined,
      },
    })
  }

  if (loading) {
    return (
      <div className="flex justify-center items-center h-64">
        <Spin size="large" tip="加载中..." />
      </div>
    )
  }

  if (error || !doc) {
    return (
      <Result
        status="404"
        title="文档未找到"
        subTitle={error || '该文档不存在或已被删除'}
        extra={
          <Button type="primary" onClick={() => navigate('/knowledge')}>
            返回知识库
          </Button>
        }
      />
    )
  }

  return (
    <div className="max-w-4xl mx-auto">
      {/* 顶部导航 */}
      <div className="mb-4">
        <Button
          type="text"
          icon={<ArrowLeftOutlined />}
          onClick={() => navigate('/knowledge')}
          className="text-gray-500 hover:text-gray-700"
        >
          返回知识库
        </Button>
      </div>

      {/* 文档内容 */}
      <Card className="shadow-sm">
        {/* 标题区 */}
        <div className="mb-6">
          <div className="flex items-start justify-between flex-wrap gap-4">
            <div className="flex items-center gap-3">
              <FileTextOutlined className="text-3xl text-green-500" />
              <div>
                <Title level={3} className="!mb-2">{doc.title}</Title>
                <div className="flex items-center gap-4 text-gray-500 text-sm">
                  {doc.gameId && (
                    <Tag color="blue">{getGameNameById(doc.gameId)}</Tag>
                  )}
                  {doc.category && (
                    <span className="flex items-center gap-1">
                      <TagOutlined />
                      <Tag color={CATEGORY_COLOR_MAP[doc.category] || 'default'}>{doc.category}</Tag>
                    </span>
                  )}
                  {doc.createdAt && (
                    <span className="flex items-center gap-1">
                      <CalendarOutlined />
                      {dayjs(doc.createdAt).format('YYYY年MM月DD日')}
                    </span>
                  )}
                </div>
              </div>
            </div>

            <Button
              type="primary"
              icon={<SendOutlined />}
              onClick={handleAskAI}
              size="large"
            >
              向 AI 提问此内容
            </Button>
          </div>
        </div>

        <Divider />

        {/* 标签 */}
        {doc.tags && (
          <div className="mb-6">
            {doc.tags.split(',').map((tag: string) => (
              <Tag key={tag.trim()} className="mb-1">{tag.trim()}</Tag>
            ))}
          </div>
        )}

        {/* 来源信息 */}
        {doc.source && (
          <div className="mb-6 text-sm text-gray-500">
            来源：{doc.source}
            {doc.url && (
              <a
                href={doc.url}
                target="_blank"
                rel="noopener noreferrer"
                className="ml-2 text-blue-500 hover:underline"
              >
                原文链接
              </a>
            )}
          </div>
        )}

        <Divider />

        {/* 正文内容 */}
        <div className="article-content">
          <Paragraph className="!text-base leading-relaxed whitespace-pre-wrap">
            {doc.content}
          </Paragraph>
        </div>
      </Card>

      {/* 底部操作 */}
      <div className="mt-6 flex justify-center gap-4">
        <Button size="large" onClick={() => navigate('/knowledge')}>
          浏览更多知识
        </Button>
        <Button type="primary" size="large" icon={<SendOutlined />} onClick={handleAskAI}>
          向 AI 提问
        </Button>
      </div>
    </div>
  )
}
