import { useState, useEffect } from 'react'
import { Card, Form, Input, Button, Avatar, Upload, message, Switch, Select, Spin } from 'antd'
import { UserOutlined, MailOutlined, PhoneOutlined, SaveOutlined, SettingOutlined, LoadingOutlined } from '@ant-design/icons'
import type { RcFile } from 'antd/es/upload/interface'
import { useAuthStore } from '../store/auth'
import { userAPI } from '../services/api'
import type { ApiResponse } from '../types'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'

export default function Profile() {
  const { user, updateUser, setPreferences } = useAuthStore()
  const [loading, setLoading] = useState(false)
  const [prefLoading, setPrefLoading] = useState(true)
  const [prefSaving, setPrefSaving] = useState(false)
  const [avatarUploading, setAvatarUploading] = useState(false)
  const [form] = Form.useForm()

  // 偏好设置状态
  const [responseStyle, setResponseStyle] = useState('详细')
  const [detailLevel, setDetailLevel] = useState('3')
  const [pushNotification, setPushNotification] = useState(true)
  const [showReasoning, setShowReasoning] = useState(true)
  const [streamOutput, setStreamOutput] = useState(true)

  // 加载用户偏好
  useEffect(() => {
    loadPreferences()
  }, [])

  const loadPreferences = async () => {
    setPrefLoading(true)
    try {
      const res = await userAPI.getPreferences()
      if (res.code === 200 && res.data) {
        const pref = res.data
        setResponseStyle(pref.responseStyle || '详细')
        setDetailLevel(String(pref.detailLevel || 3))
        setPushNotification(pref.notificationSettings?.push !== false)
        setShowReasoning(pref.customSettings?.showReasoning !== false)
        setStreamOutput(pref.customSettings?.streamOutput !== false)

        // 同步偏好到全局 store
        setPreferences({
          responseStyle: pref.responseStyle || '详细',
          detailLevel: pref.detailLevel || 3,
          pushNotification: pref.notificationSettings?.push !== false,
          showReasoning: pref.customSettings?.showReasoning !== false,
          streamOutput: pref.customSettings?.streamOutput !== false,
        })
      }
    } catch (error) {
      console.error('加载偏好失败', error)
    } finally {
      setPrefLoading(false)
    }
  }

  const savePreferences = async (updates: Record<string, any>) => {
    setPrefSaving(true)
    try {
      const res = await userAPI.updatePreferences(updates)
      if (res.code === 200) {
        // 保存成功后同步到全局 store
        setPreferences(updates)
      } else {
        message.error(res.message || '保存偏好失败')
      }
    } catch (error) {
      message.error('保存偏好失败')
    } finally {
      setPrefSaving(false)
    }
  }

  const handleResponseStyleChange = (value: string) => {
    setResponseStyle(value)
    savePreferences({ responseStyle: value })
  }

  const handleDetailLevelChange = (value: string) => {
    setDetailLevel(value)
    savePreferences({ detailLevel: parseInt(value) })
  }

  const handlePushNotificationChange = (checked: boolean) => {
    setPushNotification(checked)
    // 后端支持合并，只传变更的 key
    savePreferences({ notificationSettings: { push: checked } })
  }

  const handleShowReasoningChange = (checked: boolean) => {
    setShowReasoning(checked)
    savePreferences({ customSettings: { showReasoning: checked } })
  }

  const handleStreamOutputChange = (checked: boolean) => {
    setStreamOutput(checked)
    savePreferences({ customSettings: { streamOutput: checked } })
  }

  const onFinish = async (values: any) => {
    setLoading(true)
    try {
      const res = await userAPI.updateProfile(values)
      if (res.code === 200) {
        updateUser(values)
        message.success('保存成功')
      } else {
        message.error(res.message || '保存失败')
      }
    } catch (error) {
      message.error('保存失败')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="max-w-4xl mx-auto">
      <div className="flex gap-6">
        {/* 左侧个人信息 */}
        <Card className="flex-1">
          <div className="text-center mb-6">
            <Avatar
              size={100}
              icon={avatarUploading ? <LoadingOutlined /> : <UserOutlined />}
              src={user?.avatar ? `${API_BASE_URL.replace('/api', '')}${user.avatar}` : undefined}
            />
            <div className="mt-4">
              <Upload
                showUploadList={false}
                accept="image/jpeg,image/png,image/gif,image/webp"
                customRequest={async ({ file, onSuccess, onError }) => {
                  setAvatarUploading(true)
                  try {
                    const res = await userAPI.uploadAvatar(file as RcFile)
                    const data = res.data as unknown as ApiResponse<{ avatar: string }>
                    if (data.code === 200) {
                      updateUser({ avatar: data.data.avatar })
                      message.success(data.message || '头像上传成功')
                      onSuccess?.(data)
                    } else {
                      message.error(data.message || '上传失败')
                      onError?.(new Error(data.message || '上传失败'), data)
                    }
                  } catch (err: any) {
                    message.error(err?.message || '上传失败，请重试')
                    onError?.(err)
                  } finally {
                    setAvatarUploading(false)
                  }
                }}
                beforeUpload={(file) => {
                  const isJpgOrPng = file.type === 'image/jpeg' || file.type === 'image/png'
                    || file.type === 'image/gif' || file.type === 'image/webp'
                  if (!isJpgOrPng) {
                    message.error('仅支持 JPG/PNG/GIF/WebP 格式！')
                    return Upload.LIST_IGNORE
                  }
                  const isLt5M = file.size / 1024 / 1024 < 5
                  if (!isLt5M) {
                    message.error('头像文件不能超过 5MB！')
                    return Upload.LIST_IGNORE
                  }
                  return true
                }}
              >
                <Button loading={avatarUploading}>
                  {avatarUploading ? '上传中...' : '更换头像'}
                </Button>
              </Upload>
            </div>
          </div>

          <Form
            form={form}
            layout="vertical"
            initialValues={{
              nickname: user?.nickname,
              email: user?.email,
              phone: user?.phone,
            }}
            onFinish={onFinish}
          >
            <Form.Item label="用户名">
              <Input prefix={<UserOutlined />} value={user?.username} disabled />
            </Form.Item>

            <Form.Item
              name="nickname"
              label="昵称"
              rules={[{ required: true, message: '请输入昵称' }]}
            >
              <Input placeholder="请输入昵称" />
            </Form.Item>

            <Form.Item
              name="email"
              label="邮箱"
              rules={[
                { required: true, message: '请输入邮箱' },
                { type: 'email', message: '请输入有效邮箱' },
              ]}
            >
              <Input prefix={<MailOutlined />} placeholder="请输入邮箱" />
            </Form.Item>

            <Form.Item name="phone" label="手机号">
              <Input prefix={<PhoneOutlined />} placeholder="请输入手机号" />
            </Form.Item>

            <Form.Item>
              <Button
                type="primary"
                icon={<SaveOutlined />}
                htmlType="submit"
                loading={loading}
                block
              >
                保存修改
              </Button>
            </Form.Item>
          </Form>
        </Card>

        {/* 右侧偏好设置 */}
        <Card
          title={
            <div className="flex items-center gap-2">
              <SettingOutlined />
              <span>偏好设置</span>
              {prefSaving && <Spin size="small" />}
            </div>
          }
          className="w-80"
        >
          {prefLoading ? (
            <div className="flex justify-center py-8">
              <Spin />
            </div>
          ) : (
            <div className="space-y-4">
              <div>
                <div className="mb-2 font-medium text-sm text-gray-600">响应风格</div>
                <Select
                  value={responseStyle}
                  onChange={handleResponseStyleChange}
                  style={{ width: '100%' }}
                  options={[
                    { value: '简洁', label: '⚡ 简洁 - 直击要点' },
                    { value: '详细', label: '📖 详细 - 充分展开' },
                    { value: '专业', label: '🎯 专业 - 深度分析' },
                  ]}
                />
                <div className="text-xs text-gray-400 mt-1">
                  影响 AI 助手的回答语调与篇幅
                </div>
              </div>

              <div>
                <div className="mb-2 font-medium text-sm text-gray-600">详细程度</div>
                <Select
                  value={detailLevel}
                  onChange={handleDetailLevelChange}
                  style={{ width: '100%' }}
                  options={[
                    { value: '1', label: 'Level 1 - 极简' },
                    { value: '2', label: 'Level 2 - 简明' },
                    { value: '3', label: 'Level 3 - 适中（推荐）' },
                    { value: '4', label: 'Level 4 - 详细' },
                    { value: '5', label: 'Level 5 - 极详' },
                  ]}
                />
                <div className="text-xs text-gray-400 mt-1">
                  控制回答字数范围，1级最简，5级最详
                </div>
              </div>

              <div className="border-t pt-3">
                <div className="text-sm font-medium text-gray-600 mb-2">功能开关</div>

                <div className="flex items-center justify-between py-2">
                  <div>
                    <span className="text-sm">接收推送通知</span>
                    <div className="text-xs text-gray-400">游戏更新时推送消息</div>
                  </div>
                  <Switch checked={pushNotification} onChange={handlePushNotificationChange} />
                </div>

                <div className="flex items-center justify-between py-2">
                  <div>
                    <span className="text-sm">显示思考过程</span>
                    <div className="text-xs text-gray-400">展示 AI 分析推理步骤</div>
                  </div>
                  <Switch checked={showReasoning} onChange={handleShowReasoningChange} />
                </div>

                <div className="flex items-center justify-between py-2">
                  <div>
                    <span className="text-sm">流式输出</span>
                    <div className="text-xs text-gray-400">逐字打印 AI 回复内容</div>
                  </div>
                  <Switch checked={streamOutput} onChange={handleStreamOutputChange} />
                </div>
              </div>

              {prefSaving && (
                <div className="text-xs text-blue-500 text-center pt-2">
                  正在保存...
                </div>
              )}
            </div>
          )}
        </Card>
      </div>
    </div>
  )
}
