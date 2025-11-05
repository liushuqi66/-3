# API文档

## 认证接口
- `POST /api/auth/register` - 用户注册
- `POST /api/auth/login` - 用户登录
- `POST /api/auth/refresh` - 刷新Token

## 对话接口
- `POST /api/conversations` - 创建对话
- `GET /api/conversations` - 对话列表
- `GET /api/conversations/{id}` - 对话详情

## 知识库接口
- `POST /api/knowledge/search` - 知识库搜索

## WebSocket
- `ws://host/ws/agent` - Agent实时通信
