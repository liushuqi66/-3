import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import { ConfigProvider } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import Login from './pages/Login'
import Register from './pages/Register'
import MainLayout from './pages/MainLayout'
import Home from './pages/Home'
import Chat from './pages/Chat'
import Profile from './pages/Profile'
import Knowledge from './pages/Knowledge'
import KnowledgeDetail from './pages/KnowledgeDetail'
import Admin from './pages/Admin'
import AuthGuard from './components/AuthGuard'
import AdminGuard from './components/AdminGuard'
import { ErrorBoundary } from './components/ErrorBoundary'
import { QueryProvider } from './components/QueryProvider'
import './index.css'

function App() {
  return (
    <ErrorBoundary>
      <QueryProvider>
        <ConfigProvider locale={zhCN}>
          <BrowserRouter>
            <Routes>
              <Route path="/login" element={<Login />} />
              <Route path="/register" element={<Register />} />
              <Route path="/" element={<AuthGuard><MainLayout /></AuthGuard>}>
                <Route index element={<Navigate to="/home" replace />} />
                <Route path="home" element={<Home />} />
                <Route path="chat" element={<Chat />} />
                <Route path="chat/:conversationId" element={<Chat />} />
                <Route path="knowledge" element={<Knowledge />} />
                <Route path="knowledge/:id" element={<KnowledgeDetail />} />
                <Route path="profile" element={<Profile />} />
                <Route path="admin" element={<AdminGuard><Admin /></AdminGuard>} />
              </Route>
            </Routes>
          </BrowserRouter>
        </ConfigProvider>
      </QueryProvider>
    </ErrorBoundary>
  )
}

export default App
