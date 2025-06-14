package com.gameagent.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 消息实体类
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "t_message")
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long conversationId;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    @Builder.Default
    private Integer role = 1;  // 1:用户, 2:AI, 3:System

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(columnDefinition = "TEXT")
    private String reasoning;  // AI思考过程

    @Column(columnDefinition = "TEXT")
    private String toolCalls;  // 工具调用记录

    @Column(columnDefinition = "TEXT")
    private String attachments;  // 附件信息

    @Column(nullable = false)
    @Builder.Default
    private Integer tokenCount = 0;

    @Column(nullable = false)
    @Builder.Default
    private Integer status = 1;  // 1:成功, 0:失败, 2:生成中

    @Column(length = 50)
    private String errorCode;

    @Column(length = 500)
    private String errorMessage;

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Builder.Default
    private Integer deleted = 0;
}
