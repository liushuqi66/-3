package com.gameagent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameagent.entity.AgentTool;
import com.gameagent.repository.ToolRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 工具调用服务
 * 提供工具注册、执行、管理等功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ToolService {
    
    private final ToolRepository toolRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    private final GameDataService gameDataService;
    
    private static final String TOOL_CACHE_PREFIX = "tool:";
    private static final String TOOL_RESULT_PREFIX = "tool:result:";
    
    /**
     * 注册工具
     * @param tool 工具实体
     * @return 是否成功
     */
    public boolean registerTool(AgentTool tool) {
        log.info("注册工具: name={}", tool.getName());
        
        try {
            tool = toolRepository.save(tool);
            
            // 缓存工具信息
            String cacheKey = TOOL_CACHE_PREFIX + tool.getId();
            redisTemplate.opsForValue().set(cacheKey, tool, 1, TimeUnit.HOURS);
            
            log.info("工具注册成功: id={}", tool.getId());
            return true;
            
        } catch (Exception e) {
            log.error("工具注册失败", e);
            return false;
        }
    }
    
    /**
     * 获取工具
     * @param toolId 工具ID
     * @return 工具实体
     */
    public Optional<AgentTool> getTool(String toolId) {
        // 先从缓存获取
        String cacheKey = TOOL_CACHE_PREFIX + toolId;
        AgentTool cached = (AgentTool) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return Optional.of(cached);
        }
        
        // 从数据库获取
        return toolRepository.findById(toolId)
            .map(tool -> {
                redisTemplate.opsForValue().set(cacheKey, tool, 1, TimeUnit.HOURS);
                return tool;
            });
    }
    
    /**
     * 获取工具（按名称）
     */
    public Optional<AgentTool> getToolByName(String name) {
        return toolRepository.findByName(name);
    }
    
    /**
     * 列出所有工具
     * @param category 分类（可选）
     * @return 工具列表
     */
    public List<AgentTool> listTools(String category) {
        if (category != null && !category.isEmpty()) {
            return toolRepository.findByCategory(category);
        }
        return toolRepository.findByEnabled(1);
    }
    
    /**
     * 执行工具
     * @param toolName 工具名称
     * @param params 参数
     * @return 执行结果
     */
    public Object executeTool(String toolName, Map<String, Object> params) {
        log.info("执行工具: toolName={}, params={}", toolName, params);
        
        long startTime = System.currentTimeMillis();
        
        try {
            // 获取工具
            AgentTool tool = getToolByName(toolName)
                .orElseThrow(() -> new RuntimeException("工具不存在: " + toolName));
            
            // 验证参数
            validateToolParams(tool, params);
            
            // 检查缓存
            String cacheKey = TOOL_RESULT_PREFIX + toolName + ":" + params.hashCode();
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                log.info("工具执行命中缓存: toolName={}", toolName);
                return cached;
            }
            
            // 执行工具
            Object result = doExecuteTool(toolName, params);
            
            // 更新调用统计
            updateToolStats(tool, System.currentTimeMillis() - startTime);
            
            // 缓存结果
            redisTemplate.opsForValue().set(cacheKey, result, 5, TimeUnit.MINUTES);
            
            return result;
            
        } catch (Exception e) {
            log.error("工具执行失败: toolName={}", toolName, e);
            throw new RuntimeException("工具执行失败: " + e.getMessage());
        }
    }
    
    /**
     * 推荐工具
     * @param task 任务描述
     * @param availableTools 可用工具列表
     * @return 推荐的工具列表
     */
    public List<AgentTool> recommendTool(String task, List<String> availableTools) {
        log.info("推荐工具: task={}, availableCount={}", task, availableTools.size());
        
        // 根据任务关键词匹配工具
        List<AgentTool> recommended = new ArrayList<>();
        String lowerTask = task.toLowerCase();
        
        for (String toolName : availableTools) {
            AgentTool tool = getToolByName(toolName).orElse(null);
            if (tool == null) continue;
            
            String description = tool.getDescription() != null ? tool.getDescription().toLowerCase() : "";
            String toolNameLower = tool.getName().toLowerCase();
            
            // 简单的关键词匹配
            if (lowerTask.contains(toolNameLower) || 
                description.contains(lowerTask) ||
                isKeywordMatch(lowerTask, description)) {
                recommended.add(tool);
            }
        }
        
        // 按优先级排序
        recommended.sort((a, b) -> b.getPriority().compareTo(a.getPriority()));
        
        return recommended;
    }
    
    /**
     * 伤害计算
     * @param params 参数（角色属性、装备、技能等）
     * @return 伤害结果
     */
    public Map<String, Object> calculateDamage(Map<String, Object> params) {
        log.info("伤害计算");
        
        try {
            // 基础伤害
            double baseDamage = getDoubleParam(params, "baseDamage", 100);
            
            // 攻击力加成
            double attackBonus = getDoubleParam(params, "attackBonus", 0);
            
            // 暴击率
            double critRate = getDoubleParam(params, "critRate", 0);
            
            // 暴击伤害
            double critDamage = getDoubleParam(params, "critDamage", 1.5);
            
            // 元素伤害加成
            double elementalBonus = getDoubleParam(params, "elementalBonus", 0);
            
            // 计算
            double finalDamage = baseDamage * (1 + attackBonus / 100) * (1 + elementalBonus / 100);
            
            // 暴击计算
            boolean isCrit = Math.random() < critRate;
            if (isCrit) {
                finalDamage *= critDamage;
            }
            
            Map<String, Object> result = new HashMap<>();
            result.put("baseDamage", baseDamage);
            result.put("finalDamage", Math.round(finalDamage));
            result.put("isCrit", isCrit);
            result.put("critMultiplier", isCrit ? critDamage : 1.0);
            result.put("effectiveDamage", isCrit ? Math.round(finalDamage) : Math.round(finalDamage));
            
            return result;
            
        } catch (Exception e) {
            log.error("伤害计算失败", e);
            return Map.of("error", e.getMessage());
        }
    }
    
    /**
     * 路线规划
     * @param params 参数（起点、终点、限制条件）
     * @return 路线结果
     */
    public Map<String, Object> calculateRoute(Map<String, Object> params) {
        log.info("路线规划");
        
        try {
            String start = getStringParam(params, "start", "主城");
            String end = getStringParam(params, "end", "BOSS");
            int maxSteps = getIntParam(params, "maxSteps", 10);
            
            // 简单的路线规划（实际应使用A*或其他算法）
            List<String> route = new ArrayList<>();
            route.add(start);
            
            String current = start;
            for (int i = 0; i < maxSteps && !current.equals(end); i++) {
                // 模拟路线节点
                if (current.equals("主城")) {
                    current = "森林入口";
                } else if (current.equals("森林入口")) {
                    current = "山洞";
                } else if (current.equals("山洞")) {
                    current = "BOSS";
                }
                route.add(current);
            }
            
            Map<String, Object> result = new HashMap<>();
            result.put("start", start);
            result.put("end", end);
            result.put("route", route);
            result.put("totalSteps", route.size() - 1);
            result.put("estimatedTime", (route.size() - 1) * 5 + "分钟");
            
            return result;
            
        } catch (Exception e) {
            log.error("路线规划失败", e);
            return Map.of("error", e.getMessage());
        }
    }
    
    /**
     * 搜索游戏数据 - 委托给 GameDataService
     * @param params 搜索参数
     * @return 搜索结果
     */
    public Object searchGameData(Map<String, Object> params) {
        log.info("搜索游戏数据: params={}", params);
        
        try {
            String keyword = getStringParam(params, "keyword", "");
            int page = getIntParam(params, "page", 0);
            int pageSize = getIntParam(params, "pageSize", 10);
            
            return gameDataService.searchGames(keyword, page, pageSize);
            
        } catch (Exception e) {
            log.error("搜索游戏数据失败", e);
            return Map.of("error", e.getMessage());
        }
    }
    
    /**
     * 同步游戏数据 - 委托给 GameDataService
     * @param gameId 游戏ID
     * @param dataType 数据类型
     * @return 同步结果
     */
    public Map<String, Object> syncGameData(Long gameId, String dataType) {
        log.info("同步游戏数据: gameId={}, dataType={}", gameId, dataType);
        
        try {
            return gameDataService.syncGameData(gameId, dataType);
            
        } catch (Exception e) {
            log.error("同步游戏数据失败", e);
            return Map.of("success", false, "error", e.getMessage());
        }
    }
    
    /**
     * 验证工具参数
     * @param tool 工具
     * @param params 参数
     */
    public void validateToolParams(AgentTool tool, Map<String, Object> params) {
        log.info("验证工具参数: tool={}", tool.getName());
        
        // 从工具定义中解析参数模式
        try {
            if (tool.getParameters() != null) {
                Map<String, Object> paramSchema = objectMapper.readValue(
                    tool.getParameters(), Map.class);
                
                Map<String, Object> required = (Map<String, Object>) paramSchema.getOrDefault("required", new HashMap<>());
                
                for (String requiredParam : required.keySet()) {
                    if (!params.containsKey(requiredParam) || params.get(requiredParam) == null) {
                        throw new RuntimeException("缺少必需参数: " + requiredParam);
                    }
                }
            }
            
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.warn("参数验证模式解析失败，使用基础验证", e);
        }
    }
    
    /**
     * 解析工具结果
     * @param rawResult 原始结果
     * @param returnType 返回类型
     * @return 解析后的结果
     */
    public Object parseToolResult(Object rawResult, String returnType) {
        log.info("解析工具结果: returnType={}", returnType);
        
        try {
            if (rawResult instanceof String) {
                return objectMapper.readValue((String) rawResult, 
                    Class.forName(returnType));
            }
            return rawResult;
            
        } catch (Exception e) {
            log.error("解析工具结果失败", e);
            return rawResult;
        }
    }
    
    /**
     * 缓存工具结果
     * @param toolName 工具名称
     * @param params 参数
     * @param result 结果
     * @param ttl 过期时间（秒）
     */
    public void cacheToolResult(String toolName, Map<String, Object> params, Object result, long ttl) {
        String cacheKey = TOOL_RESULT_PREFIX + toolName + ":" + params.hashCode();
        redisTemplate.opsForValue().set(cacheKey, result, ttl, TimeUnit.SECONDS);
    }
    
    /**
     * 清除工具缓存
     * @param toolName 工具名称（可选）
     */
    public void clearToolCache(String toolName) {
        if (toolName != null && !toolName.isEmpty()) {
            String pattern = TOOL_RESULT_PREFIX + toolName + ":*";
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } else {
            // 清除所有工具缓存
            Set<String> keys = redisTemplate.keys(TOOL_RESULT_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        }
        log.info("工具缓存已清除: toolName={}", toolName);
    }
    
    /**
     * 实际执行工具
     */
    private Object doExecuteTool(String toolName, Map<String, Object> params) {
        return switch (toolName) {
            case "calculate_damage" -> calculateDamage(params);
            case "calculate_route" -> calculateRoute(params);
            case "search_game_data" -> searchGameData(params);
            case "sync_game_data" -> syncGameData(
                getLongParam(params, "gameId", 0L),
                getStringParam(params, "dataType", "")
            );
            default -> executeExternalTool(toolName, params);
        };
    }
    
    /**
     * 执行外部工具
     */
    private Object executeExternalTool(String toolName, Map<String, Object> params) {
        // 实际场景中，这里会调用外部API或服务
        return Map.of("tool", toolName, "result", "执行完成");
    }
    
    /**
     * 更新工具统计
     */
    private void updateToolStats(AgentTool tool, long executionTime) {
        try {
            int newCount = tool.getCallCount() + 1;
            double newAvgTime = (tool.getAvgResponseTime() * tool.getCallCount() + executionTime) / newCount;
            
            tool.setCallCount(newCount);
            tool.setAvgResponseTime(newAvgTime);
            
            toolRepository.save(tool);
            
        } catch (Exception e) {
            log.error("更新工具统计失败", e);
        }
    }
    
    /**
     * 关键词匹配
     */
    private boolean isKeywordMatch(String task, String description) {
        // 简单的关键词匹配
        String[] keywords = {"攻略", "装备", "技能", "伤害", "怪物", "任务", "角色", "路线", "推荐"};
        for (String keyword : keywords) {
            if (task.contains(keyword) && description.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
    
    // 辅助方法
    private double getDoubleParam(Map<String, Object> params, String key, double defaultValue) {
        Object value = params.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).doubleValue();
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
    
    private String getStringParam(Map<String, Object> params, String key, String defaultValue) {
        Object value = params.get(key);
        return value != null ? value.toString() : defaultValue;
    }
    
    private int getIntParam(Map<String, Object> params, String key, int defaultValue) {
        Object value = params.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
    
    private long getLongParam(Map<String, Object> params, String key, long defaultValue) {
        Object value = params.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
