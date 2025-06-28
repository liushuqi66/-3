import { Card, Row, Col, Statistic, List, Avatar, Tag, Spin } from 'antd'
import {
  MessageOutlined,
  BookOutlined,
  RobotOutlined,
  FireOutlined,
  ThunderboltOutlined,
  TrophyOutlined,
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import dayjs from 'dayjs'
import relativeTime from 'dayjs/plugin/relativeTime'
import 'dayjs/locale/zh-cn'
import { AVAILABLE_GAMES, HOT_GAMES_DISPLAY } from '../utils/constants'
import { useDashboardQuery, useConversationsQuery } from '../hooks/useApiQuery'

dayjs.extend(relativeTime)
dayjs.locale('zh-cn')

// 快捷入口动态生成：前两个为通用入口，后两个从游戏列表取
const quickActions = [
  {
    title: '开始对话',
    description: '与AI助手开始对话',
    icon: <MessageOutlined className="text-3xl text-blue-500" />,
    path: '/chat',
  },
  {
    title: '知识库',
    description: '浏览游戏攻略',
    icon: <BookOutlined className="text-3xl text-green-500" />,
    path: '/knowledge',
  },
  {
    title: `${AVAILABLE_GAMES[0].name}装备`,
    description: `查看${AVAILABLE_GAMES[0].name}武器推荐`,
    icon: <ThunderboltOutlined className="text-3xl text-orange-500" />,
    path: `/chat?gameId=${AVAILABLE_GAMES[0].id}&gameName=${AVAILABLE_GAMES[0].name}`,
  },
  {
    title: `${AVAILABLE_GAMES[2].name}配队`,
    description: `查看${AVAILABLE_GAMES[2].name}阵容推荐`,
    icon: <FireOutlined className="text-3xl text-red-500" />,
    path: `/chat?gameId=${AVAILABLE_GAMES[2].id}&gameName=${AVAILABLE_GAMES[2].name}`,
  },
]

export default function Home() {
  const navigate = useNavigate()

  // 使用 React Query 获取仪表盘数据（自动缓存、重取）
  const {
    data: stats,
    isLoading: statsLoading,
  } = useDashboardQuery()

  // 使用 React Query 获取最近对话
  const {
    data: convData,
    isLoading: convLoading,
  } = useConversationsQuery({ size: 50 })

  const loading = statsLoading || convLoading

  const formatRelativeTime = (dateStr: string): string => {
    return dayjs(dateStr).fromNow()
  }

  // 基于对话列表生成最近活动
  const recentActivities = (() => {
    const activities: any[] = []
    if (convData?.data?.content) {
      convData.data.content.slice(0, 5).forEach((conv: any, idx: number) => {
        activities.push({
          id: conv.id || idx,
          title: `对话: ${conv.title || '未命名'}`,
          subtitle: conv.gameName || '',
          time: conv.updatedAt ? formatRelativeTime(conv.updatedAt) : '最近',
          type: idx === 0 ? 'success' : idx === 1 ? 'info' : 'warning',
        })
      })
    }

    if (activities.length === 0) {
      activities.push(
        { id: 1, title: '欢迎使用游戏策略助手', time: '刚刚', type: 'success' },
        { id: 2, title: '开始与AI对话获取游戏攻略', time: '刚刚', type: 'info' },
      )
    }
    return activities
  })()

  return (
    <div className="space-y-6">
      {/* 统计卡片 */}
      <Row gutter={16}>
        <Col span={6}>
          <Card hoverable>
            {loading ? (
              <div className="flex justify-center py-4"><Spin /></div>
            ) : (
              <Statistic
                title="对话次数"
                value={stats?.conversationCount ?? 0}
                prefix={<MessageOutlined />}
                valueStyle={{ color: '#1890ff' }}
              />
            )}
          </Card>
        </Col>
        <Col span={6}>
          <Card hoverable>
              <Statistic
                title="知识条目"
                value={stats?.knowledgeCount ?? 0}
                prefix={<BookOutlined />}
                valueStyle={{ color: '#52c41a' }}
              />
          </Card>
        </Col>
        <Col span={6}>
          <Card hoverable>
            {loading ? (
              <div className="flex justify-center py-4"><Spin /></div>
            ) : (
              <Statistic
                title="AI回复"
                value={stats?.aiResponseCount ?? 0}
                prefix={<RobotOutlined />}
                valueStyle={{ color: '#722ed1' }}
              />
            )}
          </Card>
        </Col>
        <Col span={6}>
          <Card hoverable>
              <Statistic
                title="用户评分"
                value={stats?.rating ?? 0}
                suffix="/ 5"
                prefix={<TrophyOutlined />}
                valueStyle={{ color: '#faad14' }}
              />
          </Card>
        </Col>
      </Row>

      <Row gutter={16}>
        {/* 快捷入口 */}
        <Col span={16}>
          <Card title="快捷入口" className="mb-6">
            <Row gutter={16}>
              {quickActions.map((action, index) => (
                <Col span={6} key={index}>
                  <Card
                    hoverable
                    className="text-center cursor-pointer"
                    onClick={() => navigate(action.path)}
                  >
                    <div className="mb-2">{action.icon}</div>
                    <div className="font-medium">{action.title}</div>
                    <div className="text-xs text-gray-400">{action.description}</div>
                  </Card>
                </Col>
              ))}
            </Row>
          </Card>

          {/* 热门游戏 */}
          <Card title="热门游戏">
            <List
              itemLayout="horizontal"
              dataSource={HOT_GAMES_DISPLAY}
              renderItem={(item) => (
                <List.Item
                  actions={[
                    <Tag color="blue" key={item.id}>
                      {item.players}玩家
                    </Tag>,
                  ]}
                >
                  <List.Item.Meta
                    avatar={
                      <Avatar
                        size="large"
                        style={{ fontSize: '24px', backgroundColor: '#1890ff' }}
                      >
                        {item.icon}
                      </Avatar>
                    }
                    title={
                      <span
                        className="cursor-pointer hover:text-blue-500"
                        onClick={() => navigate(`/chat?gameId=${item.id}&gameName=${item.name}`)}
                      >
                        {item.name}
                      </span>
                    }
                    description={item.desc}
                  />
                </List.Item>
              )}
            />
          </Card>
        </Col>

        {/* 右侧边栏 */}
        <Col span={8}>
          {/* 最近活动 */}
          <Card title="最近活动" className="mb-6">
            {loading ? (
              <div className="flex justify-center py-8"><Spin /></div>
            ) : recentActivities.length === 0 ? (
              <div className="text-center text-gray-400 py-4">暂无活动记录</div>
            ) : (
              <List
                itemLayout="horizontal"
                size="small"
                dataSource={recentActivities}
                renderItem={(item) => (
                  <List.Item>
                    <List.Item.Meta
                      title={item.title}
                      description={item.time}
                    />
                    <Tag color={item.type}>
                      {item.type === 'success' && '成功'}
                      {item.type === 'info' && '信息'}
                      {item.type === 'warning' && '计算'}
                    </Tag>
                  </List.Item>
                )}
              />
            )}
          </Card>

          {/* 使用技巧 */}
          <Card title="使用技巧">
            <div className="space-y-3">
              <div className="p-3 bg-blue-50 rounded">
                <div className="font-medium text-blue-700">💬 多轮对话</div>
                <div className="text-sm text-gray-600">
                  可以连续追问，AI会记住上下文
                </div>
              </div>
              <div className="p-3 bg-green-50 rounded">
                <div className="font-medium text-green-700">🎯 精准提问</div>
                <div className="text-sm text-gray-600">
                  提供具体的游戏和角色名称效果更好
                </div>
              </div>
              <div className="p-3 bg-orange-50 rounded">
                <div className="font-medium text-orange-700">🛠️ 工具调用</div>
                <div className="text-sm text-gray-600">
                  可以让AI帮你计算伤害、规划路线
                </div>
              </div>
            </div>
          </Card>
        </Col>
      </Row>
    </div>
  )
}
