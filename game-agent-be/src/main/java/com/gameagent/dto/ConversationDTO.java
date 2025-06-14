package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 对话DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationDTO {
    
    private Long id;
    
    private Long userId;
    
    private Long gameId;
    
    private String gameName;
    
    private String title;
    
    private String summary;
    
    private Integer messageCount;
    
    private Integer status;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime updatedAt;
    
    private LocalDateTime lastMessageAt;
    
    private List<MessageResponse> recentMessages;
}
