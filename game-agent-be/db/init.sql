-- ========================================
-- 游戏攻略问答Agent系统 - 数据库初始化脚本
-- ========================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS game_agent DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE game_agent;

-- ========================================
-- 游戏表
-- ========================================
CREATE TABLE IF NOT EXISTS t_game (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '游戏ID',
    name VARCHAR(100) NOT NULL COMMENT '游戏名称',
    description VARCHAR(500) DEFAULT NULL COMMENT '游戏描述',
    category VARCHAR(50) DEFAULT NULL COMMENT '游戏类型',
    icon VARCHAR(300) DEFAULT NULL COMMENT '图标URL',
    cover_image VARCHAR(300) DEFAULT NULL COMMENT '封面图URL',
    developer VARCHAR(200) DEFAULT NULL COMMENT '开发商',
    status INT NOT NULL DEFAULT 1 COMMENT '状态: 1启用, 0禁用',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '排序权重',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted INT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_status (status),
    INDEX idx_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='游戏表';

-- ========================================
-- 用户表
-- ========================================
CREATE TABLE IF NOT EXISTS t_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '用户ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(100) NOT NULL COMMENT '密码(加密)',
    email VARCHAR(100) NOT NULL UNIQUE COMMENT '邮箱',
    phone VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    nickname VARCHAR(100) DEFAULT NULL COMMENT '昵称',
    avatar VARCHAR(500) DEFAULT NULL COMMENT '头像URL',
    bio VARCHAR(200) DEFAULT NULL COMMENT '个人简介',
    status INT NOT NULL DEFAULT 1 COMMENT '状态: 1正常, 0禁用',
    role INT NOT NULL DEFAULT 1 COMMENT '角色: 1普通, 2VIP, 3管理员',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted INT DEFAULT 0 COMMENT '逻辑删除: 0未删除, 1已删除',
    INDEX idx_username (username),
    INDEX idx_email (email),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- ========================================
-- 对话表
-- ========================================
CREATE TABLE IF NOT EXISTS t_conversation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '对话ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    game_id BIGINT NOT NULL COMMENT '游戏ID',
    game_name VARCHAR(100) DEFAULT NULL COMMENT '游戏名称',
    title VARCHAR(200) DEFAULT NULL COMMENT '对话标题',
    summary TEXT DEFAULT NULL COMMENT '对话摘要',
    message_count INT NOT NULL DEFAULT 0 COMMENT '消息数量',
    status INT NOT NULL DEFAULT 1 COMMENT '状态: 1进行中, 0已结束',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    last_message_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '最后消息时间',
    deleted INT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_user_id (user_id),
    INDEX idx_game_id (game_id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at),
    FOREIGN KEY (user_id) REFERENCES t_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='对话表';

-- ========================================
-- 消息表
-- ========================================
CREATE TABLE IF NOT EXISTS t_message (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '消息ID',
    conversation_id BIGINT NOT NULL COMMENT '对话ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role INT NOT NULL DEFAULT 1 COMMENT '角色: 1用户, 2AI, 3系统',
    content TEXT NOT NULL COMMENT '消息内容',
    reasoning TEXT DEFAULT NULL COMMENT 'AI思考过程',
    tool_calls TEXT DEFAULT NULL COMMENT '工具调用记录',
    attachments TEXT DEFAULT NULL COMMENT '附件信息',
    token_count INT DEFAULT 0 COMMENT 'Token数量',
    status INT NOT NULL DEFAULT 1 COMMENT '状态: 1成功, 0失败, 2生成中',
    error_code VARCHAR(50) DEFAULT NULL COMMENT '错误代码',
    error_message VARCHAR(500) DEFAULT NULL COMMENT '错误信息',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted INT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_conversation_id (conversation_id),
    INDEX idx_user_id (user_id),
    INDEX idx_created_at (created_at),
    FOREIGN KEY (conversation_id) REFERENCES t_conversation(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES t_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='消息表';

-- ========================================
-- 知识文档表
-- ========================================
CREATE TABLE IF NOT EXISTS t_knowledge_document (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '文档ID',
    game_id BIGINT NOT NULL COMMENT '游戏ID',
    title VARCHAR(200) NOT NULL COMMENT '标题',
    content TEXT NOT NULL COMMENT '内容',
    category VARCHAR(50) DEFAULT NULL COMMENT '分类: 攻略, 技巧, 数据, 新闻',
    source VARCHAR(200) DEFAULT NULL COMMENT '来源',
    url VARCHAR(500) DEFAULT NULL COMMENT '来源URL',
    tags VARCHAR(200) DEFAULT NULL COMMENT '标签',
    metadata TEXT DEFAULT NULL COMMENT '额外元数据JSON',
    version INT NOT NULL DEFAULT 1 COMMENT '版本号',
    status INT NOT NULL DEFAULT 1 COMMENT '索引状态: 1已索引, 0待索引, 2索引失败',
    uploader_id BIGINT DEFAULT NULL COMMENT '上传者用户ID',
    uploader_name VARCHAR(50) DEFAULT NULL COMMENT '上传者用户名',
    review_status INT NOT NULL DEFAULT 0 COMMENT '审核状态: 0待审核, 1已通过, 2已驳回',
    review_comment VARCHAR(500) DEFAULT NULL COMMENT '审核意见',
    reviewed_by BIGINT DEFAULT NULL COMMENT '审核人用户ID',
    reviewed_at TIMESTAMP DEFAULT NULL COMMENT '审核时间',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    indexed_at TIMESTAMP DEFAULT NULL COMMENT '索引时间',
    deleted INT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_game_id (game_id),
    INDEX idx_category (category),
    INDEX idx_status (status),
    INDEX idx_review_status (review_status),
    INDEX idx_uploader_id (uploader_id),
    FULLTEXT idx_fulltext (title, content)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识文档表';

-- ========================================
-- 刷新令牌表
-- ========================================
CREATE TABLE IF NOT EXISTS t_refresh_token (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '令牌ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    token VARCHAR(500) NOT NULL UNIQUE COMMENT '刷新令牌',
    device_id VARCHAR(100) DEFAULT NULL COMMENT '设备ID',
    user_agent VARCHAR(500) DEFAULT NULL COMMENT 'User-Agent',
    ip_address VARCHAR(50) DEFAULT NULL COMMENT 'IP地址',
    status INT NOT NULL DEFAULT 1 COMMENT '状态: 1有效, 0已撤销, 2已过期',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    expires_at TIMESTAMP NOT NULL COMMENT '过期时间',
    revoked_at TIMESTAMP DEFAULT NULL COMMENT '撤销时间',
    revoked_by VARCHAR(100) DEFAULT NULL COMMENT '撤销原因',
    INDEX idx_user_id (user_id),
    INDEX idx_token (token(255)),
    INDEX idx_status (status),
    FOREIGN KEY (user_id) REFERENCES t_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='刷新令牌表';

-- ========================================
-- 初始化游戏数据（ID对齐：1=CS2, 2=PUBG, 3=原神, 4=王者荣耀）
-- ========================================
INSERT INTO t_game (id, name, description, category, developer, status, sort_order)
VALUES 
(1, 'CS2', '经典团队竞技FPS射击游戏，战术与枪法的终极较量', 'FPS', 'Valve', 1, 1),
(2, 'PUBG', '大逃杀游戏开创者，百人空降绝地求生', '大逃杀', 'Krafton', 1, 2),
(3, '原神', '开放世界冒险RPG，探索七国，掌握元素之力', 'RPG', '米哈游', 1, 3),
(4, '王者荣耀', '5v5公平竞技MOBA手游，团队配合推塔制胜', 'MOBA', '腾讯天美工作室', 1, 4)
ON DUPLICATE KEY UPDATE name = VALUES(name), description = VALUES(description);

-- ========================================
-- 初始化管理员账户
-- ========================================
INSERT INTO t_user (username, password, email, nickname, role, status)
VALUES ('admin', '$2a$12$v2oX2lOtJqxK4mK94D9tAeUEaJhQrV47AWv/mwnq6qtyV5.ABrqji', 'admin@gameagent.com', '管理员', 3, 1)
ON DUPLICATE KEY UPDATE password = VALUES(password);

-- 管理员密码: admin123

-- ========================================
-- 初始化测试用户
-- ========================================
INSERT INTO t_user (username, password, email, nickname, role, status)
VALUES ('testuser', '$2a$12$v2oX2lOtJqxK4mK94D9tAeUEaJhQrV47AWv/mwnq6qtyV5.ABrqji', 'test@gameagent.com', '测试用户', 1, 1)
ON DUPLICATE KEY UPDATE password = VALUES(password);

-- 测试用户密码: admin123

-- ========================================
-- 知识文档由 DataInitializer.java 统一初始化（4个游戏×6篇=24篇）
-- 请勿在此文件中添加知识文档，避免数据冲突
-- ========================================
SELECT '数据库初始化完成! 知识文档由 DataInitializer 统一管理' AS message;
