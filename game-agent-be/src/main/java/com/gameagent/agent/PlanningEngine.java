package com.gameagent.agent;

import com.gameagent.dto.AgentRequest;
import com.gameagent.entity.Message;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 任务规划引擎
 * 实现ReAct模式的规划能力
 */
@Slf4j
@Component
public class PlanningEngine {
    
    /**
     * 任务步骤
     */
    @Data
    public static class TaskStep {
        private String task;
        private String action;
        private String toolName;
        private Map<String, Object> params;
        private int priority;
        private String expectedOutput;
        
        public TaskStep() {}
        
        public TaskStep(String task, String action, String toolName) {
            this.task = task;
            this.action = action;
            this.toolName = toolName;
            this.priority = 1;
        }
    }
    
    /**
     * 创建执行计划
     * @param userInput 用户输入
     * @param history 历史消息
     * @param availableTools 可用工具
     * @return 任务步骤列表
     */
    public List<TaskStep> createPlan(String userInput, List<Message> history, List<String> availableTools) {
        log.info("创建执行计划: userInput={}", userInput);
        
        List<TaskStep> plan = new ArrayList<>();
        
        // 分析用户意图
        String intent = analyzeIntent(userInput);
        
        switch (intent) {
            case "问候" -> {
                plan.add(new TaskStep("问候用户", "greet", "none"));
            }
            case "通用游戏知识" -> {
                plan.add(new TaskStep("基于通用知识回答", "generate", "none"));
            }
            case "攻略查询" -> {
                plan.add(new TaskStep("检索游戏攻略", "search", "semantic_search"));
                plan.add(new TaskStep("获取详细信息", "retrieve", "get_document"));
            }
            case "装备推荐" -> {
                plan.add(new TaskStep("获取角色信息", "query", "get_character_data"));
                plan.add(new TaskStep("分析最优装备", "analyze", "recommend_equipment"));
            }
            case "伤害计算" -> {
                plan.add(new TaskStep("收集伤害参数", "collect", "get_character_stats"));
                plan.add(new TaskStep("计算DPS", "calculate", "calculate_damage"));
            }
            case "任务指导" -> {
                plan.add(new TaskStep("检索任务攻略", "search", "hybrid_search"));
                plan.add(new TaskStep("规划路线", "plan", "calculate_route"));
                plan.add(new TaskStep("推荐队伍配置", "recommend", "build_optimal_team"));
            }
            default -> {
                plan.add(new TaskStep("理解问题", "understand", "none"));
                plan.add(new TaskStep("检索相关信息", "search", "hybrid_search"));
                plan.add(new TaskStep("生成回答", "generate", "none"));
            }
        }
        
        log.info("计划创建完成: steps={}", plan.size());
        return plan;
    }
    
    /**
     * 分析用户意图（支持追问、代词引用、问候和通用问题）
     */
    private String analyzeIntent(String input) {
        String lowerInput = input.toLowerCase();
        
        // 问候/自我介绍：直接返回特殊意图，让执行层跳过 RAG
        if (isGreeting(lowerInput)) {
            return "问候";
        }
        
        // 通用游戏知识：角色列表、游戏类型、玩法介绍等
        if (isGeneralGameQuestion(lowerInput)) {
            return "通用游戏知识";
        }
        
        // 攻略查询：含攻略关键词 或 含代词追问（它/那/这个/那个 暗示引用上下文）
        if (containsAny(lowerInput, "攻略", "怎么过", "如何", "通关", "怎么打", "怎么配", "打法")
                || isFollowUpQuestion(lowerInput)) {
            return "攻略查询";
        }
        if (containsAny(lowerInput, "装备", "武器", "推荐", "最强", "圣遗物", "配装", "带什么")) {
            return "装备推荐";
        }
        if (containsAny(lowerInput, "伤害", "dps", "输出", "攻击力", "面板", "暴击", "爆伤")) {
            return "伤害计算";
        }
        if (containsAny(lowerInput, "任务", "副本", "关卡", "boss", "首领", "精英")) {
            return "任务指导";
        }
        
        return "通用问答";
    }
    
    /**
     * 判断是否为问候或自我介绍
     */
    private boolean isGreeting(String input) {
        String trimmed = input.trim().toLowerCase();
        String[] greetings = {"你好", "您好", "hi", "hello", "嗨", "在吗", "在不在",
            "你是谁", "你能做什么", "你可以做什么", "介绍一下", "你可以帮我做什么"};
        for (String g : greetings) {
            if (trimmed.contains(g)) return true;
        }
        return false;
    }
    
    /**
     * 判断是否为通用游戏知识问题（无需 RAG 也能回答）
     */
    private boolean isGeneralGameQuestion(String input) {
        String trimmed = input.trim().toLowerCase();
        // 常见通用问题模式
        if (containsAny(trimmed, "有什么角色", "有哪些角色", "角色有哪些", "人物有哪些",
                "是什么类型", "是什么游戏", "怎么玩", "玩法是什么", "有哪些职业",
                "有哪些英雄", "哪个角色", "哪个英雄")) {
            return true;
        }
        return false;
    }
    
    /**
     * 判断是否为追问（代词引用、省略主语的后续问题）
     */
    private boolean isFollowUpQuestion(String input) {
        String trimmed = input.trim();
        // 代词开头的追问：它、他、她、那、这个、那个、这些、那些、什么
        if (trimmed.startsWith("它") || trimmed.startsWith("他") || trimmed.startsWith("她")
                || trimmed.startsWith("那") || trimmed.startsWith("这个") || trimmed.startsWith("那个")
                || trimmed.startsWith("这些") || trimmed.startsWith("那些")
                || trimmed.startsWith("还有") || trimmed.startsWith("然后")) {
            return true;
        }
        // 省略主语的追问：会掉什么、需要什么属性、在哪里打
        if (containsAny(input, "会掉", "掉落", "需要多少", "要多少", "在哪里", "怎么去", "属性")) {
            return true;
        }
        return false;
    }
    
    /**
     * 检查是否包含关键词
     */
    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * 评估结果
     */
    public Map<String, Object> evaluateResult(Object result, Object expected) {
        Map<String, Object> evaluation = new HashMap<>();
        
        boolean isCorrect = result != null && result.equals(expected);
        evaluation.put("isCorrect", isCorrect);
        evaluation.put("result", result);
        evaluation.put("expected", expected);
        
        if (!isCorrect) {
            evaluation.put("suggestion", "可能需要调整搜索策略或补充更多上下文");
        }
        
        return evaluation;
    }
    
    /**
     * 重新规划
     */
    public List<TaskStep> replan(List<TaskStep> originalPlan, String feedback) {
        log.info("重新规划: feedback={}", feedback);
        
        List<TaskStep> newPlan = new ArrayList<>();
        
        // 根据反馈调整计划
        if (feedback.contains("信息不足")) {
            newPlan.add(new TaskStep("补充搜索", "search", "hybrid_search"));
            newPlan.addAll(originalPlan);
        } else if (feedback.contains("结果不准确")) {
            newPlan.add(new TaskStep("精确搜索", "search", "keyword_search"));
            newPlan.add(new TaskStep("重新检索", "search", "semantic_search"));
        } else {
            newPlan.addAll(originalPlan);
        }
        
        return newPlan;
    }
}
