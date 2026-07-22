package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Agent请求
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentRequest {
    
    private String userInput;
    private Map<String, Object> context;
    private Map<String, Object> userPreferences;
    private Long conversationId;
    private List<String> availableTools;
    private String gameId;
    private Integer maxIterations;
    private Boolean stream;
}
