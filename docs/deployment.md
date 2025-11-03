# 部署指南

## Docker部署
```bash
docker-compose up -d
```

## 环境变量
| 变量 | 说明 | 默认值 |
|------|------|--------|
| MYSQL_PASSWORD | MySQL密码 | root |
| REDIS_PASSWORD | Redis密码 | - |
| JWT_SECRET | JWT密钥 | - |
| LLM_API_KEY | LLM API密钥 | - |
