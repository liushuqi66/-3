package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 仪表盘统计数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStatsDTO {
    
    private Long conversationCount;
    private Long aiResponseCount;
    private Long knowledgeCount;
    private Long gameCount;
    private Long todayConversationCount;
    private Long todayMessageCount;
    private Long favoriteGameCount;
    private Long totalToolCalls;
    private Double avgResponseTime;
}
