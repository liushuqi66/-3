# 游戏攻略问答Agent系统

基于RAG和Agent技术的智能游戏攻略问答系统，支持多轮对话、任务规划、工具调用和实时游戏数据对接。

## 项目简介

本项目旨在为游戏玩家提供智能化的攻略问答服务，通过AI Agent技术自动拆解复杂任务，协调多种工具执行，为玩家提供精准、及时、个性化的游戏辅助。

## 技术栈

### 后端
- Java 21 + Spring Boot 3.2
- Spring Cloud 微服务架构
- Spring AI + LangChain4j
- MySQL + Redis + Elasticsearch
- Kafka 消息队列
- WebSocket 实时通信

### 前端
- React 18 + TypeScript
- Vite + TailwindCSS
- Ant Design
- Zustand 状态管理

## 核心功能

### 1. 认证授权模块
- JWT双令牌认证
- RS256签名
- Redis刷新令牌白名单
- 即时令牌撤销

### 2. 对话管理模块
- 多轮对话
- 上下文记忆
- 历史记录
- 对话摘要

### 3. RAG检索模块
- 文档摄入与向量化
- 语义检索
- 关键词检索
- 混合检索与重排序

### 4. Agent规划模块
- 任务规划引擎
- ReAct执行循环
- 工具选择与调用
- 结果聚合

### 5. 工具调用模块
- 伤害计算
- 路线规划
- 装备推荐
- 数据搜索

### 6. 记忆管理模块
- 短期记忆
- 长期记忆
- 记忆压缩
- 遗忘机制

### 7. 游戏数据模块
- 实时数据同步
- 角色/装备查询
- DPS计算
- 最优队伍构建

### 8. 用户管理模块
- 用户资料
- 偏好设置
- 收藏管理
- 历史记录

## 快速开始

### 环境要求
- JDK 21+
- Node.js 18+
- MySQL 8.0+
- Redis 7.x
- Elasticsearch 8.x
- Kafka 3.x

### 后端启动

```bash
cd game-agent-be

# 编译项目
mvn clean package -DskipTests

# 运行项目
java -jar target/game-agent-be-1.0.0.jar
```

### 前端启动

```bash
cd game-agent-fe

# 安装依赖
npm install

# 启动开发服务器
npm run dev
```

### Docker Compose启动

```bash
cd game-agent-be

# 启动所有服务
docker-compose up -d
```

## 项目结构

```
game-agent-be/
├── src/main/java/com/gameagent/
│   ├── config/          # 配置类
│   ├── controller/      # 控制器层
│   ├── service/         # 服务层
│   ├── repository/      # 数据访问层
│   ├── entity/          # 实体类
│   ├── dto/             # 数据传输对象
│   ├── security/        # 安全模块
│   ├── agent/           # Agent核心
│   └── exception/       # 异常处理

game-agent-fe/
├── src/
│   ├── components/     # 组件
│   ├── pages/          # 页面
│   ├── services/       # API服务
│   ├── store/          # 状态管理
│   └── types/          # 类型定义
```

## API文档

启动后访问：http://localhost:8080/swagger-ui.html

## 测试

```bash
# 后端测试
cd game-agent-be
mvn test

# 前端测试
cd game-agent-fe
npm run lint
```

## 部署

详见 `deploy/` 目录的部署文档。

## License

MIT License
