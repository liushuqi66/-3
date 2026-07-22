package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Agent响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentResponse {
    
    private String responseId;
    private String content;
    private String reasoning;
    private List<AgentStep> steps;
    private List<ToolCall> toolCalls;
    private Map<String, Object> results;
    private String status;
    private Boolean isComplete;
    private Long executionTime;
    private String error;
    private Long totalTokens;
    private String streamContent;
    private Boolean isStreamCompleted;
    private String streamError;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgentStep {
        private Integer stepNumber;
        private String thought;
        private String action;
        private String toolUsed;
        private String observation;
        private Object toolResult;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolCall {
        private String toolName;
        private Map<String, Object> parameters;
        private Object result;
        private Boolean success;
    }
}
