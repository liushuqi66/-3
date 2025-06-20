package com.gameagent.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识文档实体类
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "t_knowledge_document")
public class KnowledgeDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long gameId;

    @Column(length = 200, nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(length = 50)
    private String category;  // 攻略, 技巧, 数据, 新闻

    @Column(length = 200)
    private String source;

    @Column(length = 500)
    private String url;

    @Column
    private String tags;

    @Column(columnDefinition = "TEXT")
    private String metadata;  // 额外元数据JSON

    @Column
    @Builder.Default
    private Integer version = 1;

    @Column(nullable = false)
    @Builder.Default
    private Integer status = 1;  // 1:已索引, 0:待索引, 2:索引失败

    /** 上传者用户ID */
    @Column
    private Long uploaderId;

    /** 上传者用户名（冗余，方便显示） */
    @Column(length = 50)
    private String uploaderName;

    /** 审核状态: 0=待审核, 1=已通过, 2=已驳回 */
    @Column(nullable = false)
    @Builder.Default
    private Integer reviewStatus = 0;

    /** 审核意见（驳回时填写） */
    @Column(length = 500)
    private String reviewComment;

    /** 审核人用户ID */
    @Column
    private Long reviewedBy;

    /** 审核时间 */
    private LocalDateTime reviewedAt;

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    private LocalDateTime indexedAt;

    @Builder.Default
    private Integer deleted = 0;

    @Transient
    private List<DocumentChunk> chunks;

    @Transient
    private Float relevanceScore;
}
