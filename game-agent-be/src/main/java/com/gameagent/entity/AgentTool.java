package com.gameagent.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Agent工具实体类 - MongoDB
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "agent_tools")
public class AgentTool {

    @Id
    private String id;

    private String name;
    private String description;

    private String category;  // 检索, 计算, 查询, 生成

    private String parameters;  // 参数定义JSON Schema
    private String returnType;  // 返回类型定义

    @Builder.Default
    private Integer enabled = 1;  // 1:启用, 0:禁用

    @Builder.Default
    private Integer priority = 0;  // 优先级

    private String examples;  // 使用示例JSON
    private String promptTemplate;  // 提示词模板

    private Map<String, Object> config;  // 工具配置

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Builder.Default
    private Integer callCount = 0;  // 调用次数

    @Builder.Default
    private Double avgResponseTime = 0.0;  // 平均响应时间
}
