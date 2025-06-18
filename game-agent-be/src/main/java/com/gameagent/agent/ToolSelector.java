package com.gameagent.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 工具选择器
 * 根据任务选择合适的工具
 */
@Slf4j
@Component
public class ToolSelector {
    
    // 工具能力映射
    private static final Map<String, List<String>> TOOL_CAPABILITIES = new HashMap<>();
    
    static {
        TOOL_CAPABILITIES.put("semantic_search", List.of("检索", "搜索", "查找", "攻略", "信息"));
        TOOL_CAPABILITIES.put("keyword_search", List.of("关键词", "精确", "特定"));
        TOOL_CAPABILITIES.put("hybrid_search", List.of("综合", "全面"));
        TOOL_CAPABILITIES.put("calculate_damage", List.of("伤害", "DPS", "输出", "攻击力"));
        TOOL_CAPABILITIES.put("calculate_route", List.of("路线", "路径", "走法", "攻略"));
        TOOL_CAPABILITIES.put("get_character_data", List.of("角色", "人物", "角色信息"));
        TOOL_CAPABILITIES.put("recommend_equipment", List.of("装备", "武器", "推荐"));
        TOOL_CAPABILITIES.put("build_optimal_team", List.of("队伍", "团队", "组队"));
    }
    
    /**
     * 选择工具
     * @param task 任务描述
     * @param availableTools 可用工具列表
     * @return 选择的工具列表
     */
    public List<String> selectTools(String task, List<String> availableTools) {
        log.info("选择工具: task={}, availableCount={}", task, availableTools.size());
        
        if (availableTools == null || availableTools.isEmpty()) {
            return getDefaultTools();
        }
        
        List<ToolScore> scores = new ArrayList<>();
        String lowerTask = task.toLowerCase();
        
        for (String toolName : availableTools) {
            List<String> capabilities = TOOL_CAPABILITIES.getOrDefault(toolName, Collections.emptyList());
            int score = calculateScore(lowerTask, capabilities);
            
            if (score > 0) {
                scores.add(new ToolScore(toolName, score));
            }
        }
        
        // 按分数排序
        scores.sort((a, b) -> b.score - a.score);
        
        // 返回分数最高的工具（最多3个）
        return scores.stream()
            .limit(3)
            .map(ts -> ts.toolName)
            .collect(Collectors.toList());
    }
    
    /**
     * 计算分数
     */
    private int calculateScore(String task, List<String> capabilities) {
        int score = 0;
        for (String capability : capabilities) {
            if (task.contains(capability)) {
                score += 10;
            }
        }
        return score;
    }
    
    /**
     * 获取默认工具
     */
    private List<String> getDefaultTools() {
        return List.of("hybrid_search", "semantic_search");
    }
    
    /**
     * 工具评分内部类
     */
    private static class ToolScore {
        String toolName;
        int score;
        
        ToolScore(String toolName, int score) {
            this.toolName = toolName;
            this.score = score;
        }
    }
}
