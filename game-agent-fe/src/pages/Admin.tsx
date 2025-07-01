import { useState, useEffect } from 'react'
import {
  Card, Tabs, Table, Button, Modal, Form, Input, Select, Tag, Space,
  message, Popconfirm, Statistic, Row, Col, Badge, Empty
} from 'antd'
import {
  PlusOutlined, EditOutlined, DeleteOutlined, ReloadOutlined,
  BookOutlined, AppstoreOutlined, DashboardOutlined,
  TeamOutlined, FileTextOutlined, CheckCircleOutlined,
  CloseCircleOutlined, AuditOutlined, ExclamationCircleOutlined
} from '@ant-design/icons'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import { adminAPI, GameInfo, AdminDashboardStats, KnowledgeDocument } from '../services/api'
import {
  AVAILABLE_GAMES,
  GAME_COLOR_MAP,
  REVIEW_STATUS_MAP,
  GAME_CATEGORY_OPTIONS,
  getGameNameById,
} from '../utils/constants'

dayjs.locale('zh-cn')

const { TextArea } = Input

export default function Admin() {
  const [activeTab, setActiveTab] = useState('dashboard')
  const [games, setGames] = useState<GameInfo[]>([])
  const [loading, setLoading] = useState(false)
  const [gameModalOpen, setGameModalOpen] = useState(false)
  const [editingGame, setEditingGame] = useState<GameInfo | null>(null)
  const [gameForm] = Form.useForm()
  const [knowledgeModalOpen, setKnowledgeModalOpen] = useState(false)
  const [selectedGameId, setSelectedGameId] = useState<number | null>(null)
  const [knowledgeForm] = Form.useForm()
  const [editKnowledgeForm] = Form.useForm()
  const [knowledgeList, setKnowledgeList] = useState<KnowledgeDocument[]>([])
  const [knowledgeLoading, setKnowledgeLoading] = useState(false)
  const [editKnowledgeModal, setEditKnowledgeModal] = useState(false)
  const [editingKnowledge, setEditingKnowledge] = useState<KnowledgeDocument | null>(null)
  const [dashboardStats, setDashboardStats] = useState<AdminDashboardStats | null>(null)

  // 审核相关状态
  const [reviewList, setReviewList] = useState<KnowledgeDocument[]>([])
  const [reviewLoading, setReviewLoading] = useState(false)
  const [rejectModalOpen, setRejectModalOpen] = useState(false)
  const [rejectDocId, setRejectDocId] = useState<number | null>(null)
  const [rejectComment, setRejectComment] = useState('')

  useEffect(() => {
    loadDashboard()
    loadGames()
  }, [])

  const loadDashboard = async () => {
    try {
      const res: any = await adminAPI.getDashboard()
      setDashboardStats(res.data)
    } catch (e) {
      console.error('加载仪表盘失败', e)
    }
  }

  const loadGames = async () => {
    setLoading(true)
    try {
      const res: any = await adminAPI.listGames()
      setGames(res.data || [])
    } catch (e: any) {
      message.error(e?.response?.data?.message || '加载游戏列表失败')
    } finally {
      setLoading(false)
    }
  }

  const loadKnowledge = async (gameId: number) => {
    setKnowledgeLoading(true)
    setSelectedGameId(gameId)
    try {
      const res: any = await adminAPI.listKnowledge(gameId)
      setKnowledgeList(res.data || [])
    } catch (e: any) {
      message.error(e?.response?.data?.message || '加载知识库失败')
    } finally {
      setKnowledgeLoading(false)
    }
  }

  // ===== 审核功能 =====
  const loadReviewList = async () => {
    setReviewLoading(true)
    try {
      const res: any = await adminAPI.listPendingReview()
      setReviewList(res.data || [])
    } catch (e: any) {
      message.error(e?.response?.data?.message || '加载审核列表失败')
    } finally {
      setReviewLoading(false)
    }
  }

  const handleApprove = async (docId: number) => {
    try {
      const res: any = await adminAPI.approveDocument(docId)
      if (res.code === 200) {
        message.success('审核通过，文档已纳入智能体记忆库')
        loadReviewList()
        loadDashboard()
      } else {
        message.error(res.message || '操作失败')
      }
    } catch (e: any) {
      message.error(e?.response?.data?.message || '操作失败')
    }
  }

  const handleOpenReject = (docId: number) => {
    setRejectDocId(docId)
    setRejectComment('')
    setRejectModalOpen(true)
  }

  const handleRejectSubmit = async () => {
    if (!rejectComment.trim()) {
      message.warning('请填写驳回理由')
      return
    }
    if (!rejectDocId) return
    try {
      const res: any = await adminAPI.rejectDocument(rejectDocId, rejectComment.trim())
      if (res.code === 200) {
        message.success('文档已驳回')
        setRejectModalOpen(false)
        loadReviewList()
        loadDashboard()
      } else {
        message.error(res.message || '操作失败')
      }
    } catch (e: any) {
      message.error(e?.response?.data?.message || '操作失败')
    }
  }

  // 游戏管理
  const handleAddGame = () => {
    setEditingGame(null)
    gameForm.resetFields()
    gameForm.setFieldsValue({ category: '', sortOrder: 0 })
    setGameModalOpen(true)
  }

  const handleEditGame = (game: GameInfo) => {
    setEditingGame(game)
    gameForm.setFieldsValue(game)
    setGameModalOpen(true)
  }

  const handleGameSubmit = async () => {
    try {
      const values = await gameForm.validateFields()
      if (editingGame) {
        await adminAPI.updateGame(editingGame.id, values)
        message.success('游戏更新成功')
      } else {
        await adminAPI.createGame(values)
        message.success('游戏添加成功')
      }
      setGameModalOpen(false)
      loadGames()
      loadDashboard()
    } catch (e: any) {
      if (e?.errorFields) return
      message.error(e?.response?.data?.message || '操作失败')
    }
  }

  const handleDeleteGame = async (gameId: number) => {
    try {
      await adminAPI.deleteGame(gameId)
      message.success('游戏已删除')
      loadGames()
      loadDashboard()
    } catch (e: any) {
      message.error(e?.response?.data?.message || '删除失败')
    }
  }

  const handleToggleStatus = async (gameId: number, checked: boolean) => {
    try {
      await adminAPI.toggleGameStatus(gameId, checked ? 1 : 0)
      message.success(`游戏已${checked ? '启用' : '禁用'}`)
      loadGames()
    } catch (e: any) {
      message.error('操作失败')
    }
  }

  // 知识库管理
  const handleAddKnowledge = (gameId: number) => {
    setSelectedGameId(gameId)
    knowledgeForm.resetFields()
    knowledgeForm.setFieldsValue({ category: '攻略', source: '管理员' })
    setEditKnowledgeModal(false)
    setEditingKnowledge(null)
    setKnowledgeModalOpen(true)
  }

  const handleEditKnowledge = (doc: KnowledgeDocument) => {
    setEditingKnowledge(doc)
    editKnowledgeForm.setFieldsValue(doc)
    setEditKnowledgeModal(true)
  }

  const handleKnowledgeSubmit = async () => {
    try {
      const values = await knowledgeForm.validateFields()
      await adminAPI.addKnowledge(selectedGameId!, values)
      message.success('知识文档添加成功')
      setKnowledgeModalOpen(false)
      if (selectedGameId) loadKnowledge(selectedGameId)
      loadDashboard()
    } catch (e: any) {
      if (e?.errorFields) return
      message.error(e?.response?.data?.message || '添加失败')
    }
  }

  const handleEditKnowledgeSubmit = async () => {
    try {
      const values = await editKnowledgeForm.validateFields()
      await adminAPI.updateKnowledge(editingKnowledge!.id, values)
      message.success('文档更新成功')
      setEditKnowledgeModal(false)
      if (selectedGameId) loadKnowledge(selectedGameId)
    } catch (e: any) {
      if (e?.errorFields) return
      message.error(e?.response?.data?.message || '更新失败')
    }
  }

  const handleDeleteKnowledge = async (docId: number) => {
    try {
      await adminAPI.deleteKnowledge(docId)
      message.success('文档已删除')
      if (selectedGameId) loadKnowledge(selectedGameId)
      loadDashboard()
    } catch (e: any) {
      message.error('删除失败')
    }
  }

  const gameColumns = [
    { title: 'ID', dataIndex: 'id', width: 60 },
    { title: '游戏名称', dataIndex: 'name', width: 150 },
    { title: '类型', dataIndex: 'category', width: 80, render: (v: string) => v ? <Tag>{v}</Tag> : '-' },
    { title: '开发商', dataIndex: 'developer', width: 150, render: (v: string) => v || '-' },
    {
      title: '状态', dataIndex: 'status', width: 80,
      render: (v: number, record: GameInfo) => (
        <Space>
          <Tag color={v === 1 ? 'green' : 'red'}>{v === 1 ? '启用' : '禁用'}</Tag>
        </Space>
      )
    },
    { title: '创建时间', dataIndex: 'createdAt', width: 170, render: (v: string) => v ? dayjs(v).format('YYYY-MM-DD HH:mm') : '-' },
    {
      title: '操作', key: 'action', width: 250,
      render: (_: any, record: GameInfo) => (
        <Space>
          <Button size="small" icon={<BookOutlined />} onClick={() => loadKnowledge(record.id)}>
            知识库
          </Button>
          <Button size="small" icon={<EditOutlined />} onClick={() => handleEditGame(record)}>
            编辑
          </Button>
          <Popconfirm title="确定删除该游戏?" onConfirm={() => handleDeleteGame(record.id)}>
            <Button size="small" danger icon={<DeleteOutlined />}>删除</Button>
          </Popconfirm>
        </Space>
      )
    }
  ]

  const knowledgeColumns = [
    { title: 'ID', dataIndex: 'id', width: 60 },
    { title: '标题', dataIndex: 'title', width: 200, ellipsis: true },
    {
      title: '分类', dataIndex: 'category', width: 80,
      render: (v: string) => <Tag color="blue">{v || '-'}</Tag>
    },
    { title: '标签', dataIndex: 'tags', width: 120, ellipsis: true, render: (v: string) => v || '-' },
    {
      title: '审核', dataIndex: 'reviewStatus', width: 80,
      render: (v: number) => <Tag color={REVIEW_STATUS_MAP[v]?.color || 'default'}>{REVIEW_STATUS_MAP[v]?.label || '未知'}</Tag>
    },
    {
      title: '上传者', dataIndex: 'uploaderName', width: 100,
      render: (v: string) => v || '管理员'
    },
    { title: '创建时间', dataIndex: 'createdAt', width: 160, render: (v: string) => v ? dayjs(v).format('YYYY-MM-DD HH:mm') : '-' },
    {
      title: '操作', key: 'action', width: 160, fixed: 'right' as const,
      render: (_: any, record: KnowledgeDocument) => (
        <Space>
          <Button size="small" icon={<EditOutlined />} onClick={() => handleEditKnowledge(record)}>
            编辑
          </Button>
          <Popconfirm title="确定删除该文档?" onConfirm={() => handleDeleteKnowledge(record.id)}>
            <Button size="small" danger icon={<DeleteOutlined />}>删除</Button>
          </Popconfirm>
        </Space>
      )
    }
  ]

  // 审核列
  const reviewColumns = [
    { title: 'ID', dataIndex: 'id', width: 60 },
    { title: '标题', dataIndex: 'title', width: 200, ellipsis: true },
    {
      title: '游戏', dataIndex: 'gameId', width: 100,
      render: (v: number) => (
        <Tag color={GAME_COLOR_MAP[v] || 'default'}>{getGameNameById(v)}</Tag>
      )
    },
    {
      title: '分类', dataIndex: 'category', width: 80,
      render: (v: string) => <Tag color="blue">{v || '-'}</Tag>
    },
    { title: '标签', dataIndex: 'tags', width: 120, ellipsis: true, render: (v: string) => v || '-' },
    {
      title: '上传者', dataIndex: 'uploaderName', width: 100,
      render: (v: string) => v || '-'
    },
    {
      title: '状态', dataIndex: 'reviewStatus', width: 80,
      render: (v: number) => <Tag color="orange">待审核</Tag>
    },
    {
      title: '内容预览', dataIndex: 'content', width: 200, ellipsis: true,
      render: (v: string) => v ? v.slice(0, 80) + '...' : '-'
    },
    { title: '提交时间', dataIndex: 'createdAt', width: 160, render: (v: string) => v ? dayjs(v).format('YYYY-MM-DD HH:mm') : '-' },
    {
      title: '操作', key: 'action', width: 200, fixed: 'right' as const,
      render: (_: any, record: KnowledgeDocument) => (
        <Space>
          <Popconfirm
            title="确认审核通过？"
            description="通过后文档将纳入智能体记忆库"
            onConfirm={() => handleApprove(record.id)}
            okText="通过"
          >
            <Button size="small" type="primary" icon={<CheckCircleOutlined />}>
              通过
            </Button>
          </Popconfirm>
          <Button
            size="small"
            danger
            icon={<CloseCircleOutlined />}
            onClick={() => handleOpenReject(record.id)}
          >
            驳回
          </Button>
        </Space>
      )
    }
  ]

  return (
    <div>
      <h1 className="text-2xl font-bold mb-6">管理后台</h1>

      <Tabs
        activeKey={activeTab}
        onChange={(key) => {
          setActiveTab(key)
          if (key === 'review') loadReviewList()
        }}
        items={[
          {
            key: 'dashboard',
            label: <span><DashboardOutlined /> 概览</span>,
            children: (
              <div>
                <Row gutter={16} className="mb-6">
                  <Col span={6}>
                    <Card>
                      <Statistic title="游戏智能体数量" value={dashboardStats?.gameCount || 0}
                        prefix={<AppstoreOutlined />} valueStyle={{ color: '#1677ff' }} />
                    </Card>
                  </Col>
                  <Col span={6}>
                    <Card>
                      <Statistic title="知识文档数量" value={dashboardStats?.knowledgeCount || 0}
                        prefix={<FileTextOutlined />} valueStyle={{ color: '#52c41a' }} />
                    </Card>
                  </Col>
                  <Col span={6}>
                    <Card>
                      <Statistic title="用户总数" value={dashboardStats?.userCount || 0}
                        prefix={<TeamOutlined />} valueStyle={{ color: '#faad14' }} />
                    </Card>
                  </Col>
                  <Col span={6}>
                    <Card>
                      <Statistic
                        title="待审核文档"
                        value={dashboardStats?.pendingReviewCount || 0}
                        prefix={<AuditOutlined />}
                        valueStyle={{ color: (dashboardStats?.pendingReviewCount ?? 0) > 0 ? '#ff4d4f' : '#52c41a' }}
                      />
                    </Card>
                  </Col>
                </Row>
              </div>
            )
          },
          {
            key: 'games',
            label: <span><AppstoreOutlined /> 游戏智能体</span>,
            children: (
              <Card
                title="游戏智能体管理"
                extra={
                  <Space>
                    <Button icon={<ReloadOutlined />} onClick={loadGames}>刷新</Button>
                    <Button type="primary" icon={<PlusOutlined />} onClick={handleAddGame}>
                      添加智能体
                    </Button>
                  </Space>
                }
              >
                <Table columns={gameColumns} dataSource={games} rowKey="id" loading={loading} pagination={false}
                  scroll={{ x: 900 }} />
              </Card>
            )
          },
          {
            key: 'review',
            label: (
              <span>
                <AuditOutlined /> 文档审核
                {(dashboardStats?.pendingReviewCount ?? 0) > 0 && (
                  <Badge count={dashboardStats?.pendingReviewCount} size="small" style={{ marginLeft: 8 }} />
                )}
              </span>
            ),
            children: (
              <Card
                title="待审核文档"
                extra={
                  <Button icon={<ReloadOutlined />} onClick={loadReviewList}>刷新</Button>
                }
              >
                {reviewList.length === 0 ? (
                  <Empty description="暂无待审核文档" />
                ) : (
                  <Table
                    columns={reviewColumns}
                    dataSource={reviewList}
                    rowKey="id"
                    loading={reviewLoading}
                    pagination={false}
                    scroll={{ x: 1100 }}
                    expandable={{
                      expandedRowRender: (record) => (
                        <div style={{ padding: '8px 0' }}>
                          <div className="font-bold mb-2">文档内容：</div>
                          <div className="bg-gray-50 p-4 rounded whitespace-pre-wrap text-sm max-h-80 overflow-y-auto">
                            {record.content}
                          </div>
                        </div>
                      ),
                    }}
                  />
                )}
              </Card>
            )
          },
          {
            key: 'knowledge',
            label: <span><BookOutlined /> 知识库管理</span>,
            children: (
              <Card
                title={selectedGameId ? `知识库管理 - ${getGameNameById(selectedGameId)}` : '请先在"游戏智能体"标签中点击某个游戏的"知识库"按钮'}
                extra={
                  selectedGameId ? (
                    <Space>
                      <Button icon={<ReloadOutlined />} onClick={() => loadKnowledge(selectedGameId)}>刷新</Button>
                      <Button type="primary" icon={<PlusOutlined />}
                        onClick={() => handleAddKnowledge(selectedGameId)}>
                        添加文档
                      </Button>
                    </Space>
                  ) : null
                }
              >
                {selectedGameId ? (
                  <Table columns={knowledgeColumns} dataSource={knowledgeList} rowKey="id" loading={knowledgeLoading}
                    pagination={false} scroll={{ x: 1000 }} />
                ) : (
                  <Empty description="请先在左侧菜单选择游戏" />
                )}
              </Card>
            )
          }
        ]}
      />

      {/* 游戏添加/编辑弹窗 */}
      <Modal
        title={editingGame ? '编辑游戏智能体' : '添加游戏智能体'}
        open={gameModalOpen}
        onCancel={() => setGameModalOpen(false)}
        onOk={handleGameSubmit}
        width={600}
        destroyOnClose
      >
        <Form form={gameForm} layout="vertical">
          <Form.Item name="name" label="游戏名称" rules={[{ required: true, message: '请输入游戏名称' }]}>
            <Input placeholder="例如：原神、王者荣耀" />
          </Form.Item>
          <Form.Item name="description" label="游戏描述">
            <TextArea rows={3} placeholder="简要描述游戏特点" />
          </Form.Item>
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item name="category" label="游戏类型">
                <Select placeholder="选择类型" allowClear>
                  {GAME_CATEGORY_OPTIONS.map(cat => (
                    <Select.Option key={cat} value={cat}>{cat}</Select.Option>
                  ))}
                </Select>
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="developer" label="开发商">
                <Input placeholder="例如：米哈游" />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="icon" label="图标URL">
            <Input placeholder="游戏图标链接（可选）" />
          </Form.Item>
          <Form.Item name="coverImage" label="封面图URL">
            <Input placeholder="游戏封面图链接（可选）" />
          </Form.Item>
          <Form.Item name="sortOrder" label="排序权重">
            <Input type="number" placeholder="数字越大越靠前" />
          </Form.Item>
        </Form>
      </Modal>

      {/* 知识文档添加弹窗 */}
      <Modal
        title="添加知识文档"
        open={knowledgeModalOpen}
        onCancel={() => setKnowledgeModalOpen(false)}
        onOk={handleKnowledgeSubmit}
        width={700}
        destroyOnClose
      >
        <Form form={knowledgeForm} layout="vertical">
          <Form.Item name="title" label="文档标题" rules={[{ required: true, message: '请输入标题' }]}>
            <Input placeholder="例如：新手入门指南" />
          </Form.Item>
          <Form.Item name="content" label="文档内容" rules={[{ required: true, message: '请输入内容' }]}>
            <TextArea rows={12} placeholder="支持Markdown格式，请输入详细的攻略内容..." />
          </Form.Item>
          <Row gutter={16}>
            <Col span={8}>
              <Form.Item name="category" label="分类">
                <Select>
                  <Select.Option value="攻略">攻略</Select.Option>
                  <Select.Option value="技巧">技巧</Select.Option>
                  <Select.Option value="数据">数据</Select.Option>
                  <Select.Option value="新闻">新闻</Select.Option>
                </Select>
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="source" label="来源">
                <Input placeholder="来源" />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="tags" label="标签">
                <Input placeholder="逗号分隔" />
              </Form.Item>
            </Col>
          </Row>
        </Form>
      </Modal>

      {/* 知识文档编辑弹窗 */}
      <Modal
        title="编辑知识文档"
        open={editKnowledgeModal}
        onCancel={() => setEditKnowledgeModal(false)}
        onOk={handleEditKnowledgeSubmit}
        width={700}
        destroyOnClose
      >
        <Form form={editKnowledgeForm} layout="vertical">
          <Form.Item name="title" label="文档标题" rules={[{ required: true, message: '请输入标题' }]}>
            <Input />
          </Form.Item>
          <Form.Item name="content" label="文档内容" rules={[{ required: true, message: '请输入内容' }]}>
            <TextArea rows={12} />
          </Form.Item>
          <Row gutter={16}>
            <Col span={8}>
              <Form.Item name="category" label="分类">
                <Select>
                  <Select.Option value="攻略">攻略</Select.Option>
                  <Select.Option value="技巧">技巧</Select.Option>
                  <Select.Option value="数据">数据</Select.Option>
                  <Select.Option value="新闻">新闻</Select.Option>
                </Select>
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="source" label="来源">
                <Input />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="tags" label="标签">
                <Input placeholder="逗号分隔" />
              </Form.Item>
            </Col>
          </Row>
        </Form>
      </Modal>

      {/* 驳回理由弹窗 */}
      <Modal
        title="驳回文档"
        open={rejectModalOpen}
        onCancel={() => setRejectModalOpen(false)}
        onOk={handleRejectSubmit}
        okText="确认驳回"
        okButtonProps={{ danger: true }}
      >
        <div className="mb-4">
          <ExclamationCircleOutlined className="text-orange-500 text-lg mr-2" />
          请填写驳回理由，用户将看到此信息
        </div>
        <TextArea
          rows={3}
          placeholder="例如：内容与游戏无关、格式不规范、缺少关键信息..."
          value={rejectComment}
          onChange={(e) => setRejectComment(e.target.value)}
        />
      </Modal>
    </div>
  )
}
