# Game AI Agent

## 项目概述
游戏AI Agent是一个基于大语言模型的智能游戏助手平台，为玩家提供游戏攻略、装备推荐、技能分析等智能服务。

## 核心功能
- **智能对话**: 基于ReAct模式的AI Agent，支持流式响应
- **游戏知识库**: 支持上传游戏攻略文档，通过RAG技术精准检索
- **记忆系统**: 短期/长期/工作记忆三层体系
- **多游戏支持**: CS2、PUBG、原神、王者荣耀等

## 技术栈
- **后端**: Spring Boot 3.2 + Java 17 + MySQL + MongoDB + Redis
- **前端**: React 18 + TypeScript + Vite + Tailwind CSS + Ant Design
- **安全**: Spring Security + JWT
- **实时通信**: WebSocket

## 快速开始
```bash
# 后端
cd game-agent-be && mvn spring-boot:run

# 前端
cd game-agent-fe && npm install && npm run dev
```

## 项目结构
```
game-agent/
├── game-agent-be/          # Spring Boot 后端
│   └── src/main/java/com/gameagent/
│       ├── config/         # 配置
│       ├── controller/     # REST API
│       ├── entity/         # 数据实体
│       ├── service/        # 业务逻辑
│       ├── security/       # JWT认证
│       └── websocket/      # WebSocket处理
├── game-agent-fe/          # React前端
│   └── src/
│       ├── components/     # 组件
│       ├── hooks/          # Hooks
│       ├── pages/          # 页面
│       ├── services/       # API服务
│       └── types/          # 类型定义
└── docs/                   # 文档
```

## License
MIT
