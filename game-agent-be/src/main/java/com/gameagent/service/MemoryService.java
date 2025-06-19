package com.gameagent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameagent.entity.Memory;
import com.gameagent.repository.MemoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 记忆管理服务
 * 提供短期记忆、长期记忆、工作记忆的管理功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemoryService {
    
    private final MemoryRepository memoryRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    
    private static final String SHORT_TERM_KEY = "memory:short_term:";
    private static final String WORKING_KEY = "memory:working:";
    private static final int MAX_SHORT_TERM_MESSAGES = 50;
    private static final int MAX_LONG_TERM_ITEMS = 100;
    
    /**
     * 添加到记忆
     * @param userId 用户ID
     * @param conversationId 对话ID
     * @param content 内容
     */
    public void addToMemory(Long userId, Long conversationId, String content) {
        log.info("添加记忆: userId={}, conversationId={}", userId, conversationId);
        
        try {
            // 添加到短期记忆
            addToShortTermMemory(userId, conversationId, content);
            
            // 添加到MongoDB持久化
            Memory memory = Memory.builder()
                .userId(userId)
                .conversationId(conversationId)
                .memoryType("SHORT_TERM")
                .content(content)
                .importance(calculateImportance(content))
                .createdAt(LocalDateTime.now())
                .lastAccessedAt(LocalDateTime.now())
                .status(1)
                .build();
            
            memoryRepository.save(memory);
            
            log.info("记忆添加成功");
            
        } catch (Exception e) {
            log.error("添加记忆失败", e);
        }
    }
    
    /**
     * 从记忆获取
     * @param userId 用户ID
     * @param conversationId 对话ID
     * @param memoryType 记忆类型
     * @param limit 数量限制
     * @return 记忆列表
     */
    public List<Memory> getFromMemory(Long userId, Long conversationId, String memoryType, int limit) {
        log.info("获取记忆: userId={}, conversationId={}, type={}, limit={}", 
            userId, conversationId, memoryType, limit);
        
        try {
            if ("WORKING".equals(memoryType)) {
                return getFromWorkingMemory(userId, conversationId, limit);
            }
            
            return memoryRepository.findByUserIdAndConversationIdAndStatusOrderByCreatedAtDesc(
                userId, conversationId, 1, PageRequest.of(0, limit));
            
        } catch (Exception e) {
            log.error("获取记忆失败", e);
            return Collections.emptyList();
        }
    }
    
    /**
     * 搜索记忆
     * @param userId 用户ID
     * @param query 查询内容
     * @return 记忆列表
     */
    public List<Memory> searchMemory(Long userId, String query) {
        log.info("搜索记忆: userId={}, query={}", userId, query);
        
        try {
            // 先在Redis中搜索
            List<Memory> redisResults = searchInRedis(userId, query);
            if (!redisResults.isEmpty()) {
                return redisResults;
            }
            
            // 在MongoDB中搜索
            return memoryRepository.findByUserIdAndContentContaining(userId, query, 
                PageRequest.of(0, 20)).getContent();
            
        } catch (Exception e) {
            log.error("搜索记忆失败", e);
            return Collections.emptyList();
        }
    }
    
    /**
     * 遗忘记忆
     * @param memoryId 记忆ID
     * @return 是否成功
     */
    public boolean forgetMemory(String memoryId) {
        log.info("遗忘记忆: memoryId={}", memoryId);
        
        try {
            Optional<Memory> memory = memoryRepository.findById(memoryId);
            if (memory.isPresent()) {
                Memory m = memory.get();
                m.setStatus(0);  // 标记为遗忘
                memoryRepository.save(m);
                return true;
            }
            return false;
            
        } catch (Exception e) {
            log.error("遗忘记忆失败", e);
            return false;
        }
    }
    
    /**
     * 压缩记忆
     * @param userId 用户ID
     * @param conversationId 对话ID
     * @return 压缩后的摘要
     */
    public String compressMemory(Long userId, Long conversationId) {
        log.info("压缩记忆: userId={}, conversationId={}", userId, conversationId);
        
        try {
            // 获取所有相关记忆
            List<Memory> memories = memoryRepository.findByUserIdAndConversationIdAndStatusOrderByCreatedAtDesc(
                userId, conversationId, 1, PageRequest.of(0, 100));
            
            if (memories.isEmpty()) {
                return "";
            }
            
            // 生成摘要
            StringBuilder content = new StringBuilder();
            for (Memory m : memories) {
                content.append(m.getContent()).append("\n");
            }
            
            // 保存为长期记忆
            Memory longTermMemory = Memory.builder()
                .userId(userId)
                .conversationId(conversationId)
                .memoryType("LONG_TERM")
                .content(content.toString())
                .summary(generateSummary(content.toString()))
                .importance(0.8f)
                .status(1)
                .createdAt(LocalDateTime.now())
                .build();
            
            memoryRepository.save(longTermMemory);
            
            // 删除旧短期记忆
            memories.forEach(m -> {
                m.setStatus(0);
                memoryRepository.save(m);
            });
            
            log.info("记忆压缩完成");
            return longTermMemory.getSummary();
            
        } catch (Exception e) {
            log.error("压缩记忆失败", e);
            return "";
        }
    }
    
    /**
     * 获取最近历史
     * @param userId 用户ID
     * @param conversationId 对话ID
     * @return 历史记忆列表
     */
    public List<Memory> getRecentHistory(Long userId, Long conversationId) {
        log.info("获取最近历史: userId={}, conversationId={}", userId, conversationId);
        
        try {
            // 优先从Redis获取
            List<Memory> workingMemory = getFromWorkingMemory(userId, conversationId, 10);
            if (!workingMemory.isEmpty()) {
                return workingMemory;
            }
            
            // 从数据库获取
            return memoryRepository.findByUserIdAndConversationIdAndStatusOrderByCreatedAtDesc(
                userId, conversationId, 1, PageRequest.of(0, 20));
            
        } catch (Exception e) {
            log.error("获取最近历史失败", e);
            return Collections.emptyList();
        }
    }
    
    /**
     * 更新记忆
     * @param memoryId 记忆ID
     * @param content 新内容
     * @return 是否成功
     */
    public boolean updateMemory(String memoryId, String content) {
        log.info("更新记忆: memoryId={}", memoryId);
        
        try {
            Optional<Memory> memory = memoryRepository.findById(memoryId);
            if (memory.isPresent()) {
                Memory m = memory.get();
                m.setContent(content);
                m.setSummary(generateSummary(content));
                m.setUpdatedAt(LocalDateTime.now());
                m.setLastAccessedAt(LocalDateTime.now());
                m.setAccessCount(m.getAccessCount() + 1);
                memoryRepository.save(m);
                return true;
            }
            return false;
            
        } catch (Exception e) {
            log.error("更新记忆失败", e);
            return false;
        }
    }
    
    /**
     * 清除所有记忆
     * @param userId 用户ID
     * @param conversationId 对话ID
     */
    public void clearAllMemory(Long userId, Long conversationId) {
        log.info("清除所有记忆: userId={}, conversationId={}", userId, conversationId);
        
        try {
            // 清除短期记忆
            String shortTermPattern = SHORT_TERM_KEY + userId + ":" + conversationId + ":*";
            Set<String> keys = redisTemplate.keys(shortTermPattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            
            // 清除工作记忆
            String workingPattern = WORKING_KEY + userId + ":" + conversationId;
            redisTemplate.delete(workingPattern);
            
            // 逻辑删除数据库记录
            memoryRepository.deleteByConversationId(conversationId);
            
            log.info("所有记忆已清除");
            
        } catch (Exception e) {
            log.error("清除记忆失败", e);
        }
    }
    
    /**
     * 添加到短期记忆（Redis）
     */
    private void addToShortTermMemory(Long userId, Long conversationId, String content) {
        String key = SHORT_TERM_KEY + userId + ":" + conversationId;
        
        // 添加到列表
        redisTemplate.opsForList().rightPush(key, content);
        
        // 限制列表长度
        Long size = redisTemplate.opsForList().size(key);
        if (size != null && size > MAX_SHORT_TERM_MESSAGES) {
            redisTemplate.opsForList().leftPop(key);
        }
        
        // 设置过期时间
        redisTemplate.expire(key, 1, TimeUnit.HOURS);
    }
    
    /**
     * 从工作记忆获取
     */
    private List<Memory> getFromWorkingMemory(Long userId, Long conversationId, int limit) {
        String key = WORKING_KEY + userId + ":" + conversationId;
        
        List<Object> items = redisTemplate.opsForList().range(key, 0, limit - 1);
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        
        return items.stream()
            .filter(item -> item instanceof Memory)
            .map(item -> (Memory) item)
            .collect(Collectors.toList());
    }
    
    /**
     * 在Redis中搜索
     */
    private List<Memory> searchInRedis(Long userId, String query) {
        // Redis简单的模式匹配搜索
        String pattern = SHORT_TERM_KEY + userId + ":*";
        Set<String> keys = redisTemplate.keys(pattern);
        
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        
        List<Memory> results = new ArrayList<>();
        for (String key : keys) {
            List<Object> items = redisTemplate.opsForList().range(key, 0, -1);
            if (items != null) {
                for (Object item : items) {
                    if (item.toString().contains(query)) {
                        Memory memory = Memory.builder()
                            .userId(userId)
                            .content(item.toString())
                            .createdAt(LocalDateTime.now())
                            .build();
                        results.add(memory);
                    }
                }
            }
        }
        
        return results;
    }
    
    /**
     * 计算重要性
     */
    private float calculateImportance(String content) {
        // 简单的重要性计算
        float importance = 0.5f;
        
        // 问题标记
        if (content.contains("?") || content.contains("？")) {
            importance += 0.1f;
        }
        
        // 关键词增强
        String[] importantKeywords = {"重要", "关键", "必须", "不要忘记", "记住"};
        for (String keyword : importantKeywords) {
            if (content.contains(keyword)) {
                importance += 0.1f;
            }
        }
        
        return Math.min(importance, 1.0f);
    }
    
    /**
     * 生成摘要
     */
    private String generateSummary(String content) {
        // 简单摘要生成
        if (content.length() <= 100) {
            return content;
        }
        return content.substring(0, 100) + "...";
    }
}
