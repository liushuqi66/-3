import { useState, useEffect } from 'react'
import {
  Card, Input, List, Tag, Empty, Spin, Pagination, Select, Button, Modal, Form,
  message, Space, Checkbox, Divider, Tooltip
} from 'antd'
import {
  SearchOutlined, FileTextOutlined, UploadOutlined, EyeOutlined
} from '@ant-design/icons'
import { useNavigate, useSearchParams } from 'react-router-dom'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import { knowledgeAPI, KnowledgeDocument, PresetTagsData } from '../services/api'
import {
  AVAILABLE_GAMES,
  KNOWLEDGE_CATEGORIES_WITH_ALL,
  CATEGORY_COLOR_MAP,
  GAME_COLOR_MAP,
  REVIEW_STATUS_MAP,
  getGameNameById,
} from '../utils/constants'

dayjs.locale('zh-cn')

const { TextArea } = Input

export default function Knowledge() {
  const [searchKeyword, setSearchKeyword] = useState('')
  const [selectedCategory, setSelectedCategory] = useState('全部')
  const [selectedGameId, setSelectedGameId] = useState<number>(1)
  const [loading, setLoading] = useState(false)
  const [documents, setDocuments] = useState<KnowledgeDocument[]>([])
  const [total, setTotal] = useState(0)
  const [page, setPage] = useState(0)
  const [pageSize] = useState(20)
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()

  // 上传相关状态
  const [uploadModalOpen, setUploadModalOpen] = useState(false)
  const [uploadLoading, setUploadLoading] = useState(false)
  const [uploadForm] = Form.useForm()
  const [presetTags, setPresetTags] = useState<PresetTagsData | null>(null)
  const [selectedPresetTags, setSelectedPresetTags] = useState<string[]>([])
  const [customTagInput, setCustomTagInput] = useState('')
  const [customTags, setCustomTags] = useState<string[]>([])

  // 我的上传
  const [myUploadsOpen, setMyUploadsOpen] = useState(false)
  const [myUploads, setMyUploads] = useState<KnowledgeDocument[]>([])
  const [myUploadsTotal, setMyUploadsTotal] = useState(0)
  const [myPage, setMyPage] = useState(0)

  useEffect(() => {
    const urlGameId = searchParams.get('gameId')
    if (urlGameId) {
      setSelectedGameId(parseInt(urlGameId))
    }
  }, [searchParams])

  const fetchDocuments = async () => {
    setLoading(true)
    try {
      const params: { gameId?: number; category?: string; keyword?: string; page: number; size: number } = {
        gameId: selectedGameId,
        page,
        size: pageSize,
      }
      if (searchKeyword.trim()) {
        params.keyword = searchKeyword.trim()
      } else if (selectedCategory !== '全部') {
        params.category = selectedCategory
      }

      const res = await knowledgeAPI.list(params)
      if (res.code === 200 && res.data) {
        setDocuments(res.data.content || [])
        setTotal(res.data.totalElements || 0)
      } else {
        setDocuments([])
        setTotal(0)
      }
    } catch {
      setDocuments([])
      setTotal(0)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchDocuments()
  }, [selectedCategory, page, selectedGameId])

  const handleSearch = () => {
    setPage(0)
    fetchDocuments()
  }

  // ===== 上传功能 =====
  const fetchPresetTags = async (gameCategory: string) => {
    try {
      const res: any = await knowledgeAPI.getPresetTags(gameCategory)
      if (res.code === 200 && res.data) {
        setPresetTags(res.data)
      }
    } catch {
      // ignore
    }
  }

  const handleOpenUpload = () => {
    setSelectedPresetTags([])
    setCustomTags([])
    setCustomTagInput('')
    uploadForm.resetFields()
    uploadForm.setFieldsValue({ gameId: selectedGameId, category: '攻略' })
    const game = AVAILABLE_GAMES.find(g => g.id === selectedGameId)
    if (game) fetchPresetTags(game.category)
    setUploadModalOpen(true)
  }

  const togglePresetTag = (tag: string) => {
    setSelectedPresetTags(prev =>
      prev.includes(tag) ? prev.filter(t => t !== tag) : [...prev, tag]
    )
  }

  const addCustomTag = () => {
    const val = customTagInput.trim()
    if (val && !customTags.includes(val) && !selectedPresetTags.includes(val)) {
      setCustomTags(prev => [...prev, val])
    }
    setCustomTagInput('')
  }

  const removeCustomTag = (tag: string) => {
    setCustomTags(prev => prev.filter(t => t !== tag))
  }

  const handleUploadSubmit = async () => {
    try {
      const values = await uploadForm.validateFields()
      setUploadLoading(true)
      const allTags = [...selectedPresetTags, ...customTags].join(',')
      const res: any = await knowledgeAPI.upload({
        ...values,
        tags: allTags,
      })
      if (res.code === 200) {
        message.success('文档已提交，等待管理员审核')
        setUploadModalOpen(false)
        fetchDocuments()
      } else {
        message.error(res.message || '提交失败')
      }
    } catch (e: any) {
      if (e?.errorFields) return
      message.error(e?.response?.data?.message || '提交失败')
    } finally {
      setUploadLoading(false)
    }
  }

  // ===== 我的上传 =====
  const fetchMyUploads = async (pageNum = 0) => {
    try {
      const res: any = await knowledgeAPI.getMyUploads({ page: pageNum, size: 10 })
      if (res.code === 200 && res.data) {
        setMyUploads(res.data.content || [])
        setMyUploadsTotal(res.data.totalElements || 0)
        setMyPage(pageNum)
      }
    } catch {
      // ignore
    }
  }

  const handleOpenMyUploads = () => {
    fetchMyUploads(0)
    setMyUploadsOpen(true)
  }

  return (
    <div>
      <Card className="mb-4">
        <div className="flex gap-4 items-center flex-wrap">
          <Select
            value={selectedGameId}
            onChange={(val) => {
              setSelectedGameId(val)
              setPage(0)
            }}
            style={{ width: 140 }}
            options={AVAILABLE_GAMES.map((g) => ({ value: g.id, label: g.name }))}
          />
          <Input.Search
            placeholder="搜索知识库..."
            size="large"
            value={searchKeyword}
            onChange={(e) => setSearchKeyword(e.target.value)}
            onSearch={handleSearch}
            enterButton
            className="flex-1"
          />
          <Space>
            <Button icon={<UploadOutlined />} type="primary" onClick={handleOpenUpload}>
              上传文档
            </Button>
            <Button icon={<EyeOutlined />} onClick={handleOpenMyUploads}>
              我的上传
            </Button>
          </Space>
        </div>

        <div className="mt-4 flex gap-2 flex-wrap">
          {KNOWLEDGE_CATEGORIES_WITH_ALL.map((cat) => (
            <Tag
              key={cat}
              color={selectedCategory === cat ? 'blue' : 'default'}
              className="cursor-pointer px-3 py-1 text-sm"
              onClick={() => {
                setSelectedCategory(cat)
                setPage(0)
                setSearchKeyword('')
              }}
            >
              {cat}
            </Tag>
          ))}
        </div>
      </Card>

      <Card title={`知识库${total > 0 ? `（共 ${total} 篇）` : ''}`}>
        {loading ? (
          <div className="flex justify-center py-10">
            <Spin size="large" />
          </div>
        ) : documents.length === 0 ? (
          <Empty description="暂无相关内容" />
        ) : (
          <>
            <List
              itemLayout="vertical"
              dataSource={documents}
              renderItem={(item) => (
                <List.Item
                  className="cursor-pointer hover:bg-gray-50 p-4 rounded transition-all"
                  onClick={() => navigate(`/knowledge/${item.id}`)}
                  actions={[
                    item.updatedAt && (
                      <span key="date">{dayjs(item.updatedAt).format('YYYY-MM-DD')}</span>
                    ),
                    item.source && (
                      <span key="source">来源：{item.source}</span>
                    ),
                  ]}
                >
                  <List.Item.Meta
                    avatar={<FileTextOutlined className="text-2xl text-green-500" />}
                    title={<span className="font-medium text-lg">{item.title}</span>}
                    description={
                      <div className="flex gap-2 mt-2 flex-wrap">
                        {item.gameId && (
                          <Tag color={GAME_COLOR_MAP[item.gameId] || 'default'}>
                            {getGameNameById(item.gameId)}
                          </Tag>
                        )}
                        {item.category && (
                          <Tag color={CATEGORY_COLOR_MAP[item.category] || 'default'}>
                            {item.category}
                          </Tag>
                        )}
                        {item.tags && item.tags.split(',').map((tag: string) => (
                          <Tag key={tag.trim()}>{tag.trim()}</Tag>
                        ))}
                        {item.content && (
                          <span className="text-gray-400 text-sm ml-2">
                            {item.content.slice(0, 100)}...
                          </span>
                        )}
                      </div>
                    }
                  />
                </List.Item>
              )}
            />

            {total > pageSize && (
              <div className="flex justify-center mt-6">
                <Pagination
                  current={page + 1}
                  pageSize={pageSize}
                  total={total}
                  onChange={(p) => setPage(p - 1)}
                  showSizeChanger={false}
                  showTotal={(t) => `共 ${t} 条`}
                />
              </div>
            )}
          </>
        )}
      </Card>

      {/* ===== 上传文档弹窗 ===== */}
      <Modal
        title="上传知识文档"
        open={uploadModalOpen}
        onCancel={() => setUploadModalOpen(false)}
        onOk={handleUploadSubmit}
        confirmLoading={uploadLoading}
        width={720}
        destroyOnClose
        okText="提交审核"
      >
        <Form form={uploadForm} layout="vertical">
          <Form.Item name="gameId" label="所属游戏" rules={[{ required: true, message: '请选择游戏' }]}>
            <Select
              placeholder="选择游戏"
              onChange={(val: number) => {
                const game = AVAILABLE_GAMES.find(g => g.id === val)
                if (game) fetchPresetTags(game.category)
              }}
            >
              {AVAILABLE_GAMES.map(g => (
                <Select.Option key={g.id} value={g.id}>{g.name}（{g.category}）</Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item name="title" label="文档标题" rules={[{ required: true, message: '请输入标题' }]}>
            <Input placeholder="例如：新手入门指南" />
          </Form.Item>

          <Form.Item name="content" label="文档内容" rules={[{ required: true, message: '请输入内容' }]}>
            <TextArea rows={10} placeholder="支持 Markdown 格式，请详细描述攻略内容..." />
          </Form.Item>

          <Form.Item name="category" label="分类">
            <Select>
              {KNOWLEDGE_CATEGORIES_WITH_ALL.filter(c => c !== '全部').map(c => (
                <Select.Option key={c} value={c}>{c}</Select.Option>
              ))}
            </Select>
          </Form.Item>

          {/* 标签选择 */}
          <Form.Item label="标签（可选择预设或自定义）">
            {presetTags?.gameTags && presetTags.gameTags.length > 0 && (
              <>
                <div className="text-gray-500 text-sm mb-2">游戏专属标签（点击选择）：</div>
                <div className="flex flex-wrap gap-2 mb-3">
                  {presetTags.gameTags.map(tag => (
                    <Tag
                      key={tag}
                      color={selectedPresetTags.includes(tag) ? 'blue' : 'default'}
                      className="cursor-pointer"
                      onClick={() => togglePresetTag(tag)}
                    >
                      {selectedPresetTags.includes(tag) ? '✓ ' : '+ '}{tag}
                    </Tag>
                  ))}
                </div>
              </>
            )}

            {presetTags?.common && presetTags.common.length > 0 && (
              <>
                <div className="text-gray-500 text-sm mb-2">通用标签：</div>
                <div className="flex flex-wrap gap-2 mb-3">
                  {presetTags.common.map(tag => (
                    <Tag
                      key={tag}
                      color={selectedPresetTags.includes(tag) ? 'blue' : 'default'}
                      className="cursor-pointer"
                      onClick={() => togglePresetTag(tag)}
                    >
                      {selectedPresetTags.includes(tag) ? '✓ ' : '+ '}{tag}
                    </Tag>
                  ))}
                </div>
              </>
            )}

            <Divider style={{ margin: '8px 0' }} />

            <div className="text-gray-500 text-sm mb-2">自定义标签：</div>
            <div className="flex flex-wrap gap-2 mb-2">
              {customTags.map(tag => (
                <Tag key={tag} closable color="purple" onClose={() => removeCustomTag(tag)}>
                  {tag}
                </Tag>
              ))}
            </div>
            <Space>
              <Input
                placeholder="输入自定义标签"
                value={customTagInput}
                onChange={e => setCustomTagInput(e.target.value)}
                onPressEnter={addCustomTag}
                style={{ width: 200 }}
              />
              <Button onClick={addCustomTag} size="small">添加</Button>
            </Space>
          </Form.Item>

          <Form.Item name="source" label="来源（可选）">
            <Input placeholder="例如：个人经验、官方Wiki" />
          </Form.Item>
        </Form>
      </Modal>

      {/* ===== 我的上传弹窗 ===== */}
      <Modal
        title="我的上传记录"
        open={myUploadsOpen}
        onCancel={() => setMyUploadsOpen(false)}
        footer={null}
        width={800}
      >
        {myUploads.length === 0 ? (
          <Empty description="暂无上传记录" />
        ) : (
          <List
            dataSource={myUploads}
            pagination={{
              total: myUploadsTotal,
              pageSize: 10,
              current: myPage + 1,
              onChange: (p) => fetchMyUploads(p - 1),
              showTotal: (t) => `共 ${t} 条`,
            }}
            renderItem={(item) => (
              <List.Item
                actions={[
                  <Tag key="status" color={REVIEW_STATUS_MAP[item.reviewStatus ?? 0]?.color}>
                    {REVIEW_STATUS_MAP[item.reviewStatus ?? 0]?.label}
                  </Tag>,
                ]}
              >
                <List.Item.Meta
                  title={
                    <Space>
                      <span>{item.title}</span>
                      <Tag color={GAME_COLOR_MAP[item.gameId] || 'default'}>
                        {getGameNameById(item.gameId)}
                      </Tag>
                    </Space>
                  }
                  description={
                    <div>
                      {item.reviewStatus === 2 && item.reviewComment && (
                        <div className="text-red-500 mt-1">
                          驳回理由：{item.reviewComment}
                        </div>
                      )}
                      <div className="text-gray-400 text-sm mt-1">
                        上传时间：{dayjs(item.createdAt).format('YYYY-MM-DD HH:mm')}
                        {item.reviewedAt && ` · 审核时间：${dayjs(item.reviewedAt).format('YYYY-MM-DD HH:mm')}`}
                      </div>
                    </div>
                  }
                />
              </List.Item>
            )}
          />
        )}
      </Modal>
    </div>
  )
}
