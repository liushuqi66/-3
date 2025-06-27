import { useState } from 'react'
import { useNavigate, Link, useLocation } from 'react-router-dom'
import { Form, Input, Button, Card, message, Checkbox } from 'antd'
import { UserOutlined, LockOutlined } from '@ant-design/icons'
import { authAPI } from '../services/api'
import { useAuthStore } from '../store/auth'

export default function Login() {
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()
  const location = useLocation()
  const { setAuth } = useAuthStore()

  const from = (location.state as any)?.from?.pathname || '/home'
  const rememberedUser = localStorage.getItem('rememberedUser') || ''

  const onFinish = async (values: { username: string; password: string; remember: boolean }) => {
    setLoading(true)
    try {
      const res = await authAPI.login({
        username: values.username,
        password: values.password,
      })

      if (res.code === 200) {
        const { accessToken, refreshToken, user } = res.data
        setAuth(user, accessToken, refreshToken)

        // 处理"记住我"功能
        if (values.remember) {
          localStorage.setItem('rememberedUser', values.username)
        } else {
          localStorage.removeItem('rememberedUser')
        }

        message.success('登录成功')
        navigate(from, { replace: true })
      } else {
        message.error(res.message || '登录失败')
      }
    } catch (error: any) {
      message.error(error.response?.data?.message || '登录失败')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-blue-500 to-purple-600">
      <Card className="w-96 shadow-xl">
        <div className="text-center mb-6">
          <h1 className="text-2xl font-bold text-gray-800">游戏攻略问答Agent</h1>
          <p className="text-gray-500 mt-2">智能游戏助手，让游戏更简单</p>
        </div>

        <Form
          name="login"
          initialValues={{ username: rememberedUser, remember: !!rememberedUser }}
          onFinish={onFinish}
          size="large"
        >
          <Form.Item
            name="username"
            rules={[{ required: true, message: '请输入用户名' }]}
          >
            <Input prefix={<UserOutlined />} placeholder="用户名" />
          </Form.Item>

          <Form.Item
            name="password"
            rules={[{ required: true, message: '请输入密码' }]}
          >
            <Input.Password prefix={<LockOutlined />} placeholder="密码" />
          </Form.Item>

          <Form.Item name="remember" valuePropName="checked">
            <Checkbox>记住我</Checkbox>
          </Form.Item>

          <Form.Item>
            <Button type="primary" htmlType="submit" block loading={loading}>
              登录
            </Button>
          </Form.Item>

          <div className="text-center">
            还没有账号？{' '}
            <Link to="/register" className="text-blue-500">
              立即注册
            </Link>
          </div>
        </Form>
      </Card>
    </div>
  )
}
