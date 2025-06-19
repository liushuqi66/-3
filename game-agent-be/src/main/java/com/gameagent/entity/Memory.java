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

/**
 * 记忆实体类 - MongoDB
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "memories")
@CompoundIndex(name = "user_conversation_idx", def = "{'userId': 1, 'conversationId': 1}")
public class Memory {

    @Id
    private String id;

    @Indexed
    private Long userId;

    @Indexed
    private Long conversationId;

    @Indexed
    private String memoryType;  // SHORT_TERM, LONG_TERM, WORKING

    @Field("content")
    private String content;

    @Field("summary")
    private String summary;  // 压缩后的摘要

    @Builder.Default
    private Float importance = 0.5f;  // 重要性评分 0-1

    @Builder.Default
    private Integer accessCount = 0;  // 访问次数

    private LocalDateTime lastAccessedAt;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Builder.Default
    private Integer status = 1;  // 1:活跃, 0:已遗忘
}
