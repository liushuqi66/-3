-- ========================================
-- 数据库迁移脚本 v2 - 添加知识文档审核功能
-- 使用方法: 在 game_agent 数据库中执行此脚本
-- ========================================

USE game_agent;

-- 1. 添加审核相关字段
ALTER TABLE t_knowledge_document
    ADD COLUMN IF NOT EXISTS uploader_id BIGINT DEFAULT NULL COMMENT '上传者用户ID' AFTER `status`,
    ADD COLUMN IF NOT EXISTS uploader_name VARCHAR(50) DEFAULT NULL COMMENT '上传者用户名' AFTER `uploader_id`,
    ADD COLUMN IF NOT EXISTS review_status INT NOT NULL DEFAULT 0 COMMENT '审核状态: 0待审核, 1已通过, 2已驳回' AFTER `uploader_name`,
    ADD COLUMN IF NOT EXISTS review_comment VARCHAR(500) DEFAULT NULL COMMENT '审核意见' AFTER `review_status`,
    ADD COLUMN IF NOT EXISTS reviewed_by BIGINT DEFAULT NULL COMMENT '审核人用户ID' AFTER `review_comment`,
    ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP DEFAULT NULL COMMENT '审核时间' AFTER `reviewed_by`;

-- 2. 添加索引
ALTER TABLE t_knowledge_document
    ADD INDEX IF NOT EXISTS idx_review_status (review_status),
    ADD INDEX IF NOT EXISTS idx_uploader_id (uploader_id);

-- 3. 将已有数据设置为审核通过（历史数据默认通过）
UPDATE t_knowledge_document SET review_status = 1 WHERE review_status = 0;

SELECT '数据库迁移 v2 完成！' AS message;
