package com.gameagent.service;

import com.gameagent.dto.DashboardStatsDTO;
import com.gameagent.entity.Memory;
import com.gameagent.repository.AgentAnalyticsRepository;
import com.gameagent.repository.ConversationRepository;
import com.gameagent.repository.KnowledgeDocumentRepository;
import com.gameagent.repository.MemoryRepository;
import com.gameagent.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 仪表盘服务
 * 提供首页统计数据
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final KnowledgeDocumentRepository knowledgeDocumentRepository;
    private final AgentAnalyticsRepository agentAnalyticsRepository;
    private final MemoryRepository memoryRepository;

    /**
     * 获取用户仪表盘统计
     */
    public DashboardStatsDTO getUserStats(Long userId) {
        log.info("获取用户仪表盘统计: userId={}", userId);

        try {
            LocalDateTime todayStart = LocalDate.now().atStartOfDay();
            
            long conversationCount = conversationRepository.countByUserId(userId);
            long knowledgeCount = knowledgeDocumentRepository.count();
            
            long todayConversationCount = conversationRepository
                    .findByUserIdOrderByUpdatedAtDesc(userId, PageRequest.of(0, 5))
                    .size();
            
            long todayMessageCount = 0;
            long aiResponseCount = 0;
            long totalToolCalls = 0;
            double avgResponseTime = 0.0;

            // 尝试获取分析数据
            try {
                long analyticsCount = agentAnalyticsRepository.countByUserId(userId);
                long successCount = agentAnalyticsRepository.countSuccessfulByUserId(userId);
                
                var analytics = agentAnalyticsRepository
                        .findByUserIdAndTimestampBetween(userId, todayStart, LocalDateTime.now());
                
                totalToolCalls = analytics.stream()
                        .mapToLong(a -> a.getToolCallCount() != null ? a.getToolCallCount() : 0)
                        .sum();
                
                if (!analytics.isEmpty()) {
                    avgResponseTime = analytics.stream()
                            .mapToLong(a -> a.getExecutionTimeMs() != null ? a.getExecutionTimeMs() : 0)
                            .average()
                            .orElse(0.0);
                }
                aiResponseCount = successCount;
            } catch (Exception e) {
                log.warn("获取分析数据失败(非关键): {}", e.getMessage());
            }

            return DashboardStatsDTO.builder()
                    .conversationCount(conversationCount)
                    .aiResponseCount(aiResponseCount)
                    .knowledgeCount(knowledgeCount)
                    .todayConversationCount(todayConversationCount)
                    .todayMessageCount(todayMessageCount)
                    .favoriteGameCount(0L)
                    .totalToolCalls(totalToolCalls)
                    .avgResponseTime(avgResponseTime)
                    .build();

        } catch (Exception e) {
            log.error("获取仪表盘统计失败", e);
            return DashboardStatsDTO.builder()
                    .conversationCount(0L)
                    .aiResponseCount(0L)
                    .knowledgeCount(0L)
                    .build();
        }
    }
}
