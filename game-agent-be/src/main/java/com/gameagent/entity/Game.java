package com.gameagent.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 游戏实体类 - 管理游戏的基本信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "t_game")
@EntityListeners(AuditingEntityListener.class)
public class Game {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(length = 50)
    private String category;  // MOBA, RPG, FPS, etc.

    @Column(length = 300)
    private String icon;

    @Column(length = 300)
    private String coverImage;

    @Column(length = 200)
    private String developer;

    @Column(nullable = false)
    @Builder.Default
    private Integer status = 1;  // 1:启用, 0:禁用

    @Column(nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;  // 排序权重

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Builder.Default
    private Integer deleted = 0;
}
