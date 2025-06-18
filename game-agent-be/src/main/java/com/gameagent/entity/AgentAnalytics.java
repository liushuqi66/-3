package com.gameagent.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Agent 分析追踪实体 - MongoDB
 * 记录 Agent 每次请求的性能指标和分析数据，用于监控和优化
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "agent_analytics")
@CompoundIndex(name = "conv_time_idx", def = "{'conversationId': 1, 'timestamp': -1}")
public class AgentAnalytics {

    @Id
    private String id;

    /** 对话ID */
    @Indexed
    private Long conversationId;

    /** 用户ID */
    @Indexed
    private Long userId;

    /** 游戏ID */
    private Long gameId;

    /** 请求类型：QUERY, TOOL_CALL, STREAM, ERROR */
    @Indexed
    private String requestType;

    /** 用户原始输入（截断） */
    @Field("user_input_preview")
    private String userInputPreview;

    /** 响应内容长度 */
    private Integer responseLength;

    /** 执行耗时（毫秒） */
    private Long executionTimeMs;

    /** 工具调用次数 */
    @Builder.Default
    private Integer toolCallCount = 0;

    /** 使用的工具名称列表 */
    private java.util.List<String> toolsUsed;

    /** Token 消耗量 */
    private Integer tokenCount;

    /** 是否使用缓存结果 */
    @Builder.Default
    private boolean cacheHit = false;

    /** 是否成功 */
    @Builder.Default
    private boolean success = true;

    /** 错误信息（如有） */
    private String errorMessage;

    /** 额外元数据 */
    private Map<String, Object> metadata;

    /** 时间戳 */
    @Indexed
    @CreatedDate
    private LocalDateTime timestamp;

    @LastModifiedDate
    private LocalDateTime updatedAt;
}
