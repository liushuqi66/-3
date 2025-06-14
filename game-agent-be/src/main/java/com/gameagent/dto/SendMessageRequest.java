package com.gameagent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 发送消息请求DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendMessageRequest {
    
    @NotNull(message = "对话ID不能为空")
    private Long conversationId;
    
    @NotBlank(message = "消息内容不能为空")
    private String content;
    
    private Map<String, Object> metadata;  // 额外元数据
    
    private Boolean stream;  // 是否流式响应
}
