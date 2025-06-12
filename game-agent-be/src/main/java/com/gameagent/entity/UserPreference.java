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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 用户偏好实体类
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "user_preferences")
public class UserPreference {
    
    @Id
    private String id;
    
    @Indexed
    private Long userId;
    
    // 游戏偏好
    private List<Long> favoriteGames;  // 收藏的游戏
    private List<String> favoriteGenres;  // 喜欢的类型
    
    // AI对话偏好
    private String preferredLanguage;  // 偏好语言
    private String responseStyle;  // 响应风格: 简洁/详细/专业
    private Integer detailLevel;  // 详细程度 1-5
    
    // 通知偏好
    private Map<String, Boolean> notificationSettings;  // 通知设置
    
    // 个性化设置
    private Map<String, Object> customSettings;  // 自定义设置
    
    @CreatedDate
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    private LocalDateTime updatedAt;
}
