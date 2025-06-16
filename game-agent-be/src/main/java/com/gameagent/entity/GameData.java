package com.gameagent.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 游戏数据实体类 - MongoDB
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "game_data")
public class GameData {

    @Id
    private String id;

    @Indexed
    private Long gameId;

    @Indexed
    private String dataType;  // CHARACTER, EQUIPMENT, MONSTER, SKILL, ITEM

    @Indexed
    private String name;

    @Field("description")
    private String description;

    private Map<String, Object> attributes;  // 属性数据
    private Map<String, Object> stats;  // 统计数据

    private String rarity;  // 稀有度
    private String imageUrl;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Indexed
    private LocalDateTime lastSyncedAt;

    @Builder.Default
    private Integer version = 1;
}
