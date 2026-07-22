package com.gameagent.repository;

import com.gameagent.entity.AgentAnalytics;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Agent分析仓库
 */
@Repository
public interface AgentAnalyticsRepository extends MongoRepository<AgentAnalytics, String> {
    
    List<AgentAnalytics> findByUserId(Long userId);
    List<AgentAnalytics> findByConversationId(String conversationId);
    List<AgentAnalytics> findByGameId(Long gameId);
    
    @Query(value = "{ 'userId': ?0 }", count = true)
    long countByUserId(Long userId);
    
    @Query(value = "{ 'userId': ?0, 'success': true }", count = true)
    long countSuccessfulByUserId(Long userId);
    
    List<AgentAnalytics> findByUserIdAndTimestampBetween(Long userId, 
            java.time.LocalDateTime start, java.time.LocalDateTime end);
    
    List<AgentAnalytics> findByConversationIdOrderByTimestampDesc(Long conversationId);
    
    Page<AgentAnalytics> findByUserId(Long userId, Pageable pageable);
    
    @Aggregation(pipeline = {
            "{ $match: { 'timestamp': { $gte: ?0, $lte: ?1 } } }",
            "{ $group: { _id: { $hour: '$timestamp' }, count: { $sum: 1 }, avgTime: { $avg: '$executionTimeMs' } } }",
            "{ $sort: { _id: 1 } }"
    })
    List<Map> aggregateHourlyStats(LocalDateTime start, LocalDateTime end);
    
    @Aggregation(pipeline = {
            "{ $match: { 'timestamp': { $gte: ?0 } } }",
            "{ $group: { _id: { $dateToString: { format: '%Y-%m-%d', date: '$timestamp' } }, count: { $sum: 1 }, avgTime: { $avg: '$executionTimeMs' } } }",
            "{ $sort: { _id: 1 } }"
    })
    List<Map> aggregateDailyTrend(LocalDateTime since);
}
