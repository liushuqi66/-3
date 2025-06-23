package com.gameagent.service;

import com.gameagent.entity.AgentAnalytics;
import com.gameagent.repository.AgentAnalyticsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Agent 分析追踪服务
 * 异步记录 Agent 每次请求的性能数据到 MongoDB，不影响主流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final AgentAnalyticsRepository analyticsRepository;

    /**
     * 异步记录一次 Agent 请求的分析数据
     */
    @Async
    public void recordRequest(Long conversationId, Long userId, Long gameId,
                               String requestType, String userInput, int responseLength,
                               long executionTimeMs, int toolCallCount,
                               List<String> toolsUsed, int tokenCount,
                               boolean success, String errorMessage) {
        try {
            AgentAnalytics analytics = AgentAnalytics.builder()
                    .conversationId(conversationId)
                    .userId(userId)
                    .gameId(gameId)
                    .requestType(requestType)
                    .userInputPreview(userInput != null && userInput.length() > 200
                            ? userInput.substring(0, 200) + "..." : userInput)
                    .responseLength(responseLength)
                    .executionTimeMs(executionTimeMs)
                    .toolCallCount(toolCallCount)
                    .toolsUsed(toolsUsed)
                    .tokenCount(tokenCount)
                    .success(success)
                    .errorMessage(errorMessage)
                    .metadata(new HashMap<>())
                    .timestamp(LocalDateTime.now())
                    .build();

            analyticsRepository.save(analytics);
            log.debug("分析数据已记录: convId={}, type={}, time={}ms",
                    conversationId, requestType, executionTimeMs);

        } catch (Exception e) {
            // 分析记录失败不应影响主流程
            log.warn("记录分析数据失败(非关键): {}", e.getMessage());
        }
    }

    /**
     * 获取对话的分析数据
     */
    public List<AgentAnalytics> getConversationAnalytics(Long conversationId) {
        return analyticsRepository.findByConversationIdOrderByTimestampDesc(conversationId);
    }

    /**
     * 获取用户的请求统计摘要
     */
    public Map<String, Object> getUserSummary(Long userId) {
        Map<String, Object> summary = new HashMap<>();

        try {
            List<AgentAnalytics> recent = analyticsRepository
                    .findByUserId(userId, org.springframework.data.domain.PageRequest.of(0, 100))
                    .getContent();

            long count = recent.size();
            double avgTime = recent.stream()
                    .mapToLong(AgentAnalytics::getExecutionTimeMs)
                    .average().orElse(0);
            long errors = recent.stream()
                    .filter(a -> !a.isSuccess())
                    .count();
            int totalTokens = recent.stream()
                    .mapToInt(a -> a.getTokenCount() != null ? a.getTokenCount() : 0)
                    .sum();

            summary.put("totalRequests", count);
            summary.put("avgResponseTimeMs", Math.round(avgTime));
            summary.put("errorCount", errors);
            summary.put("errorRate", count > 0 ? String.format("%.1f%%", errors * 100.0 / count) : "0%");
            summary.put("totalTokens", totalTokens);
        } catch (Exception e) {
            log.warn("获取用户分析摘要失败: {}", e.getMessage());
            summary.put("error", e.getMessage());
        }

        return summary;
    }

    /**
     * 获取整体系统摘要
     */
    public Map<String, Object> getSystemSummary() {
        Map<String, Object> summary = new HashMap<>();
        try {
            long totalRecords = analyticsRepository.count();
            summary.put("totalAnalyticsRecords", totalRecords);
            summary.put("timestamp", LocalDateTime.now());
        } catch (Exception e) {
            log.warn("获取系统分析摘要失败: {}", e.getMessage());
        }
        return summary;
    }

    /**
     * 获取指定时间范围内的统计（用于仪表盘）
     */
    public List<Map> getHourlyStats(LocalDateTime start, LocalDateTime end) {
        try {
            return analyticsRepository.aggregateHourlyStats(start, end);
        } catch (Exception e) {
            log.warn("获取小时级统计失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 获取每日趋势（最近N天）
     */
    public List<Map> getDailyTrend(int days) {
        try {
            LocalDateTime since = LocalDateTime.now().minusDays(days);
            return analyticsRepository.aggregateDailyTrend(since);
        } catch (Exception e) {
            log.warn("获取每日趋势失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }
}
