package com.gameagent.agent;

import com.gameagent.dto.AgentRequest;
import com.gameagent.entity.Message;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 任务规划引擎（优化版）
 * 实现ReAct模式的规划能力，支持 LLM 语义意图分类 + 关键词兜底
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
     * 意图分类结果
     */
    @Data
    public static class IntentResult {
        private String intent;
        private String gameName;
        private String characterName;
        private String equipmentName;
        private int confidence;
        private String reasoning;

        public static IntentResult of(String intent) {
            IntentResult r = new IntentResult();
            r.intent = intent;
            r.confidence = 80;
            return r;
        }
    }

    // === 意图分类 Few-Shot Prompt（精简版，减少 token 消耗） ===
    private static final String INTENT_CLASSIFY_PROMPT = """
        你是游戏意图分类器。根据用户问题，输出 JSON 格式的分类结果：

        {"intent":"意图类别","game":"游戏名(可选)","character":"角色名(可选)","equipment":"装备名(可选)","confidence":85}

        意图类别：
        - greeting：问候/自我介绍/你好/在吗/你是谁
        - strategy：攻略/怎么打/怎么过/通关/技巧/打法/配队/阵容/出装
        - equipment：装备/武器/推荐/圣遗物/配装/带什么装备/铭文/天赋
        - damage：伤害/输出/dps/攻击力/面板/暴击/爆伤/计算/对比
        - quest：任务/副本/关卡/boss/首领/精英怪/怎么去/在哪里
        - character：角色/英雄信息/属性/技能/背景/有哪些
        - comparison：对比/哪个好/区别/A和B/谁更强/选择/哪一个
        - general：游戏介绍/是什么类型/怎么玩/玩法/新手入门/其他

        示例：
        用户："你好" → {"intent":"greeting","confidence":95}
        用户："原神甘雨用什么武器" → {"intent":"equipment","game":"原神","character":"甘雨","confidence":92}
        用户："CS2怎么压枪" → {"intent":"strategy","game":"CS2","confidence":90}
        用户："甘雨和神里绫华谁适合新手" → {"intent":"comparison","game":"原神","character":"甘雨","confidence":88}
        用户："王者荣耀有哪些射手" → {"intent":"character","game":"王者荣耀","confidence":85}
        用户："原神是什么游戏" → {"intent":"general","game":"原神","confidence":85}

        用户问题：""";

    /**
     * 创建执行计划（增强版：LLM 语义分类 + 关键词兜底）
     */
    public List<TaskStep> createPlan(String userInput, List<Message> history,
                                      List<String> availableTools, ChatLanguageModel chatModel) {
        log.info("创建执行计划: userInput={}", userInput);

        // 1. 优先用 LLM 做意图分类
        IntentResult intentResult = analyzeIntentWithLLM(userInput, chatModel);

        // 2. 根据意图创建计划（优化工具链组合）
        List<TaskStep> plan = buildPlanByIntent(intentResult, userInput);

        log.info("计划创建完成: intent={}, confidence={}, steps={}",
            intentResult.getIntent(), intentResult.getConfidence(), plan.size());
        return plan;
    }

    /**
     * 兼容旧版调用（无 ChatLanguageModel 时）
     */
    public List<TaskStep> createPlan(String userInput, List<Message> history, List<String> availableTools) {
        return createPlan(userInput, history, availableTools, null);
    }

    /**
     * 根据意图构建计划
     */
    private List<TaskStep> buildPlanByIntent(IntentResult intent, String userInput) {
        List<TaskStep> plan = new ArrayList<>();
        Map<String, Object> params = new HashMap<>();
        params.put("query", userInput);
        if (intent.getCharacterName() != null) {
            params.put("characterName", intent.getCharacterName());
        }
        if (intent.getGameName() != null) {
            params.put("gameFilter", intent.getGameName());
        }
        if (intent.getEquipmentName() != null) {
            params.put("equipmentName", intent.getEquipmentName());
        }

        switch (intent.getIntent()) {
            case "greeting" -> {
                TaskStep step = new TaskStep("问候用户", "greet", "none");
                step.setParams(params);
                plan.add(step);
            }
            case "strategy" -> {
                // 攻略查询：混合检索 + 文档获取
                TaskStep s1 = new TaskStep("混合检索攻略", "search", "hybrid_search");
                s1.setParams(new HashMap<>(params));
                plan.add(s1);
                TaskStep s2 = new TaskStep("获取详细文档", "retrieve", "get_document");
                s2.setParams(new HashMap<>(params));
                plan.add(s2);
            }
            case "equipment" -> {
                // 装备推荐：角色数据 + 装备推荐
                TaskStep s1 = new TaskStep("获取角色数据", "query", "get_character_data");
                s1.setParams(new HashMap<>(params));
                plan.add(s1);
                TaskStep s2 = new TaskStep("推荐最优装备", "analyze", "recommend_equipment");
                s2.setParams(new HashMap<>(params));
                s2.setPriority(2);
                plan.add(s2);
            }
            case "damage" -> {
                // 伤害计算：角色属性 + 伤害计算
                TaskStep s1 = new TaskStep("获取角色属性", "collect", "get_character_stats");
                s1.setParams(new HashMap<>(params));
                plan.add(s1);
                TaskStep s2 = new TaskStep("计算伤害输出", "calculate", "calculate_damage");
                s2.setParams(new HashMap<>(params));
                s2.setPriority(2);
                plan.add(s2);
            }
            case "quest" -> {
                // 任务指导：混合检索 + 路线 + 队伍
                TaskStep s1 = new TaskStep("检索任务攻略", "search", "hybrid_search");
                s1.setParams(new HashMap<>(params));
                plan.add(s1);
                TaskStep s2 = new TaskStep("规划路线", "plan", "calculate_route");
                s2.setParams(new HashMap<>(params));
                plan.add(s2);
                TaskStep s3 = new TaskStep("推荐队伍配置", "recommend", "build_optimal_team");
                s3.setParams(new HashMap<>(params));
                s3.setPriority(2);
                plan.add(s3);
            }
            case "character" -> {
                // 角色信息：角色数据 + 文档获取
                TaskStep s1 = new TaskStep("查询角色信息", "query", "get_character_data");
                s1.setParams(new HashMap<>(params));
                plan.add(s1);
                TaskStep s2 = new TaskStep("获取详细介绍", "retrieve", "semantic_search");
                s2.setParams(new HashMap<>(params));
                plan.add(s2);
            }
            case "comparison" -> {
                // 对比分析：需要更全面的信息 + 角色数据
                TaskStep s1 = new TaskStep("语义检索", "search", "semantic_search");
                s1.setParams(new HashMap<>(params));
                plan.add(s1);
                TaskStep s2 = new TaskStep("关键词检索", "search", "keyword_search");
                s2.setParams(new HashMap<>(params));
                plan.add(s2);
                TaskStep s3 = new TaskStep("获取角色数据", "query", "get_character_data");
                s3.setParams(new HashMap<>(params));
                s3.setPriority(2);
                plan.add(s3);
            }
            default -> {
                // general / unknown：混合检索兜底
                TaskStep s1 = new TaskStep("理解问题", "understand", "none");
                s1.setParams(params);
                plan.add(s1);
                TaskStep s2 = new TaskStep("检索相关信息", "search", "hybrid_search");
                s2.setParams(new HashMap<>(params));
                plan.add(s2);
                TaskStep s3 = new TaskStep("生成回答", "generate", "none");
                s3.setParams(params);
                plan.add(s3);
            }
        }

        return plan;
    }

    // ============ LLM 语义意图分类 ============

    /**
     * 使用 LLM 做 Few-Shot 意图分类（主分类器）
     */
    private IntentResult analyzeIntentWithLLM(String userInput, ChatLanguageModel chatModel) {
        // 先用关键词做快速预检（低延迟）
        IntentResult quick = quickIntentCheck(userInput);
        if (quick.getConfidence() >= 95) {
            return quick;
        }

        // LLM 不可用时，使用关键词结果
        if (chatModel == null) {
            log.info("LLM 不可用，使用关键词分类: intent={}", quick.getIntent());
            return quick;
        }

        try {
            String prompt = INTENT_CLASSIFY_PROMPT + userInput + "\"\n\n请输出 JSON：";
            String llmOutput = chatModel.generate(prompt);
            log.info("LLM 意图分类输出: {}", llmOutput);

            return parseIntentJson(llmOutput, quick);
        } catch (Exception e) {
            log.warn("LLM 意图分类失败，降级为关键词匹配: {}", e.getMessage());
            return quick;
        }
    }

    /**
     * 关键词快速预检（高置信度时直接返回）
     */
    private IntentResult quickIntentCheck(String input) {
        String lower = input.toLowerCase().trim();

        // 问候 — 最高置信度
        if (isGreeting(lower)) {
            IntentResult r = IntentResult.of("greeting");
            r.setConfidence(95);
            return r;
        }

        // 组合模式：对比分析
        if (containsAny(lower, "对比", "哪个好", "区别", "vs", "谁更强", "选择") ||
            (containsAny(lower, "和", "跟", "与") &&
             (containsAny(lower, "区别", "好", "强", "厉害", "适合")))) {
            IntentResult r = IntentResult.of("comparison");
            r.setConfidence(85);
            return r;
        }

        // 逐类别检测
        IntentResult r = new IntentResult();
        r.setConfidence(60);

        if (containsAny(lower, "攻略", "怎么过", "通关", "怎么打", "怎么配", "打法",
            "配队", "阵容", "搭配", "出装", "铭文", "天赋")) {
            r.setIntent("strategy");
            r.setConfidence(75);
        } else if (containsAny(lower, "装备", "武器", "最强", "圣遗物", "配装", "带什么")) {
            r.setIntent("equipment");
            r.setConfidence(75);
        } else if (containsAny(lower, "伤害", "dps", "输出", "攻击力", "面板", "暴击", "爆伤")) {
            r.setIntent("damage");
            r.setConfidence(75);
        } else if (containsAny(lower, "任务", "副本", "关卡", "boss", "首领", "精英")) {
            r.setIntent("quest");
            r.setConfidence(75);
        } else if (containsAny(lower, "角色", "英雄", "技能", "属性", "背景", "有哪些")) {
            r.setIntent("character");
            r.setConfidence(70);
        } else if (isGeneralGameQuestion(lower)) {
            r.setIntent("general");
            r.setConfidence(70);
        } else if (isFollowUpQuestion(lower)) {
            r.setIntent("strategy");
            r.setConfidence(65);
        } else {
            r.setIntent("general");
            r.setConfidence(50);
        }

        return r;
    }

    /**
     * 解析 LLM 返回的 JSON 意图分类
     */
    private IntentResult parseIntentJson(String llmOutput, IntentResult fallback) {
        try {
            // 尝试提取 JSON 块
            String json = llmOutput;
            int jsonStart = json.indexOf('{');
            int jsonEnd = json.lastIndexOf('}');
            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                json = json.substring(jsonStart, jsonEnd + 1);
            }

            // 手动解析避免依赖 JSON 库
            IntentResult r = new IntentResult();
            r.setIntent(extractJsonValue(json, "intent", fallback.getIntent()));
            r.setGameName(extractJsonValue(json, "game", null));
            r.setCharacterName(extractJsonValue(json, "character", null));
            r.setEquipmentName(extractJsonValue(json, "equipment", null));

            String confStr = extractJsonValue(json, "confidence", "80");
            try {
                r.setConfidence(Integer.parseInt(confStr.trim()));
            } catch (NumberFormatException e) {
                r.setConfidence(80);
            }

            return r;
        } catch (Exception e) {
            log.warn("JSON 解析失败: {}", e.getMessage());
            return fallback;
        }
    }

    private String extractJsonValue(String json, String key, String defaultValue) {
        String pattern = "\"" + key + "\"\\s*:\\s*\"([^\"]*)\"";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        if (m.find()) {
            String value = m.group(1);
            return value.isEmpty() ? defaultValue : value;
        }
        return defaultValue;
    }

    // ============ 关键词辅助方法 ============

    private boolean isGreeting(String input) {
        String trimmed = input.trim();
        String[] greetings = {"你好", "您好", "hi", "hello", "嗨", "在吗", "在不在",
            "你是谁", "你能做什么", "你可以做什么", "介绍一下", "你可以帮我做什么"};
        for (String g : greetings) {
            if (trimmed.contains(g)) return true;
        }
        return false;
    }

    private boolean isGeneralGameQuestion(String input) {
        return containsAny(input, "有什么角色", "有哪些角色", "角色有哪些", "人物有哪些",
            "是什么类型", "是什么游戏", "怎么玩", "玩法是什么", "有哪些职业",
            "有哪些英雄", "哪个角色", "哪个英雄", "新手入门", "新手怎么玩", "新手攻略");
    }

    private boolean isFollowUpQuestion(String input) {
        String trimmed = input.trim();
        if (trimmed.startsWith("它") || trimmed.startsWith("他") || trimmed.startsWith("她")
            || trimmed.startsWith("那") || trimmed.startsWith("这个") || trimmed.startsWith("那个")
            || trimmed.startsWith("这些") || trimmed.startsWith("那些")
            || trimmed.startsWith("还有") || trimmed.startsWith("然后")) {
            return true;
        }
        return containsAny(input, "会掉", "掉落", "需要多少", "要多少", "在哪里", "怎么去", "属性");
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) return true;
        }
        return false;
    }

    // ============ 结果评估 ============

    /**
     * 评估工具执行结果质量
     */
    public Map<String, Object> evaluateResult(Object result, Object expected) {
        Map<String, Object> evaluation = new HashMap<>();

        boolean hasContent = result != null;
        boolean isListAndNotEmpty = result instanceof List && !((List<?>) result).isEmpty();

        boolean isCorrect = hasContent && (isListAndNotEmpty || result.equals(expected));
        evaluation.put("isCorrect", isCorrect);
        evaluation.put("result", result);
        evaluation.put("expected", expected);

        if (!isCorrect) {
            evaluation.put("suggestion", "结果为空或不充分，可能需要调整搜索策略或补充更多上下文");
            evaluation.put("needReplan", true);
        } else {
            evaluation.put("needReplan", false);
        }

        return evaluation;
    }

    /**
     * 评估工具结果质量（新增：返回结构化的反馈）
     */
    public Map<String, Object> evaluateToolResult(Object toolResult, String toolName) {
        Map<String, Object> eval = new HashMap<>();
        eval.put("toolName", toolName);

        if (toolResult == null) {
            eval.put("quality", "EMPTY");
            eval.put("feedback", "工具 " + toolName + " 返回空结果");
            eval.put("needReplan", true);
            return eval;
        }

        if (toolResult instanceof List<?> list) {
            if (list.isEmpty()) {
                eval.put("quality", "EMPTY_LIST");
                eval.put("feedback", "搜索结果为空，建议扩大搜索范围或更换搜索策略");
                eval.put("needReplan", true);
            } else {
                eval.put("quality", "OK");
                eval.put("resultCount", list.size());
                eval.put("needReplan", false);
            }
        } else if (toolResult instanceof Map<?, ?> map && map.containsKey("error")) {
            eval.put("quality", "ERROR");
            eval.put("feedback", "工具执行出错: " + map.get("error"));
            eval.put("needReplan", true);
        } else {
            eval.put("quality", "OK");
            eval.put("needReplan", false);
        }

        return eval;
    }

    // ============ 增强重规划 ============

    /**
     * 增强版重新规划（支持 LLM 分析反馈 + 动态调整策略）
     */
    public List<TaskStep> replan(List<TaskStep> originalPlan, String feedback,
                                  ChatLanguageModel chatModel, Map<String, Object> context) {
        log.info("重新规划: feedback={}", feedback);

        // LLM 分析失败原因并给出策略建议
        String strategySuggestion = analyzeFailureWithLLM(feedback, context, chatModel);

        if (strategySuggestion != null) {
            return buildReplanByStrategy(strategySuggestion, originalPlan, feedback);
        }

        // LLM 不可用时的规则兜底
        return ruleBasedReplan(originalPlan, feedback);
    }

    /**
     * 原始 replan 方法（兼容旧调用）
     */
    public List<TaskStep> replan(List<TaskStep> originalPlan, String feedback) {
        return replan(originalPlan, feedback, null, null);
    }

    /**
     * 使用 LLM 分析失败原因
     */
    private String analyzeFailureWithLLM(String feedback, Map<String, Object> context,
                                          ChatLanguageModel chatModel) {
        if (chatModel == null) return null;
        try {
            String prompt = "分析以下搜索结果失败的原因，输出简短的优化策略（一句话）：\n" +
                "反馈: " + feedback + "\n" +
                "上下文: " + (context != null ? context.toString() : "无") + "\n" +
                "策略选项: [扩大搜索词/切换检索模式/增加游戏域过滤/使用更具体的实体名/放宽匹配条件]\n" +
                "输出：";
            return chatModel.generate(prompt);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 根据 LLM 策略建议构建新计划
     */
    private List<TaskStep> buildReplanByStrategy(String strategy, List<TaskStep> originalPlan,
                                                   String feedback) {
        List<TaskStep> newPlan = new ArrayList<>();

        if (strategy.contains("扩大搜索词") || strategy.contains("更具体")) {
            newPlan.add(new TaskStep("精确关键词搜索", "search", "keyword_search"));
        }
        if (strategy.contains("切换检索") || strategy.contains("语义")) {
            newPlan.add(new TaskStep("语义扩大搜索", "search", "semantic_search"));
        }
        if (strategy.contains("混合")) {
            newPlan.add(new TaskStep("混合补充搜索", "search", "hybrid_search"));
        }
        if (strategy.contains("游戏域过滤")) {
            newPlan.add(new TaskStep("限定领域搜索", "search", "keyword_search"));
        }

        // 如果无明确策略，至少尝试混合搜索
        if (newPlan.isEmpty()) {
            newPlan.add(new TaskStep("补充搜索", "search", "hybrid_search"));
        }

        // 追加原有生成步骤
        for (PlanningEngine.TaskStep step : originalPlan) {
            if ("generate".equals(step.getAction()) || "none".equals(step.getToolName())) {
                newPlan.add(step);
            }
        }

        return newPlan;
    }

    /**
     * 规则兜底重规划
     */
    private List<TaskStep> ruleBasedReplan(List<TaskStep> originalPlan, String feedback) {
        List<TaskStep> newPlan = new ArrayList<>();

        if (feedback.contains("信息不足") || feedback.contains("空结果") || feedback.contains("EMPTY")) {
            newPlan.add(new TaskStep("扩大范围重新搜索", "search", "hybrid_search"));
            if (!hasTool(originalPlan, "semantic_search")) {
                newPlan.add(new TaskStep("语义补充搜索", "search", "semantic_search"));
            }
            if (!hasTool(originalPlan, "keyword_search")) {
                newPlan.add(new TaskStep("关键词精确搜索", "search", "keyword_search"));
            }
        } else if (feedback.contains("不准确") || feedback.contains("ERROR")) {
            newPlan.add(new TaskStep("重新关键词搜索", "search", "keyword_search"));
            newPlan.add(new TaskStep("语义补充搜索", "search", "semantic_search"));
        } else {
            // 兜底：混合搜索补充
            newPlan.add(new TaskStep("补充搜索", "search", "hybrid_search"));
        }

        // 追加原有非搜索步骤
        for (PlanningEngine.TaskStep step : originalPlan) {
            if ("generate".equals(step.getAction()) ||
                (!step.getToolName().contains("search") && !"none".equals(step.getToolName()))) {
                newPlan.add(step);
            }
        }

        return newPlan;
    }

    private boolean hasTool(List<TaskStep> plan, String toolName) {
        return plan.stream().anyMatch(s -> toolName.equals(s.getToolName()));
    }
}
