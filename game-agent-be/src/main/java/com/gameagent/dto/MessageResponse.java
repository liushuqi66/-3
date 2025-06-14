package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 消息响应DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageResponse {
    
    private Long id;
    
    private Long conversationId;
    
    private Integer role;
    
    private String roleName;
    
    private String content;
    
    private String reasoning;
    
    private String toolCalls;
    
    private String attachments;
    
    private Integer tokenCount;
    
    private Integer status;
    
    private LocalDateTime createdAt;
    
    private Map<String, Object> metadata;
}
