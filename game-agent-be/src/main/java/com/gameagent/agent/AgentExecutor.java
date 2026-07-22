package com.gameagent.agent;

import com.gameagent.dto.AgentRequest;
import com.gameagent.dto.AgentResponse;
import com.gameagent.dto.SearchResult;
import com.gameagent.entity.GameData;
import com.gameagent.entity.Message;
import com.gameagent.repository.GameDataRepository;
import com.gameagent.repository.KnowledgeDocumentRepository;
import com.gameagent.service.FallbackKnowledgeService;
import com.gameagent.service.RAGService;
import com.gameagent.service.ToolService;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Agent执行器
 * 执行ReAct循环：检索知识库 → LLM生成基于RAG上下文的精准回答
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentExecutor {

    private final RAGService ragService;
    private final ToolService toolService;
    private final FallbackKnowledgeService fallbackKnowledgeService;
    private final GameDataRepository gameDataRepository;
    private final KnowledgeDocumentRepository knowledgeDocumentRepository;

    private static final int MAX_ITERATIONS = 10;
    private static final int CONTEXT_WINDOW_RECENT = 6;    // 近 3 轮保留原文
    private static final int CONTEXT_WINDOW_SUMMARY = 20;  // 最多 10 轮用于摘要
    private static final int MESSAGE_MAX_LENGTH = 500;     // 单条消息最大长度

    /** ======= 系统提示词：基于 RAG 知识，受当前游戏域约束 ======= */
    private static final String SYSTEM_PROMPT = """
        你是一个专业的游戏攻略助手，名叫"灵枢"。请严格遵守以下规则：

        ## 角色定位
        - 你是游戏玩家的专属攻略伙伴，像一位热心的老玩家朋友，精通各类游戏知识
        - 你同时是"当前会话绑定游戏"的专属智能体，只能围绕该游戏作答
        - 回答风格：像资深玩家在分享经验 —— 亲切自然、有温度、接地气

        ## 核心规则（必须遵守）
        1. **游戏域隔离**：你只能回答与当前会话游戏相关的问题。如果用户问题明显属于其他游戏，友好告知"这部分我不太了解哦，咱们聊聊当前游戏吧～"，禁止跳到其他游戏作答。
        2. **优先使用提供的【参考知识】回答问题**。如果提供了参考知识，请基于它组织答案。
        3. **如果【参考知识】不足以回答或为空，你可以使用自己已掌握的通用游戏知识回答**，但必须在当前游戏范围内；要诚实、不编造具体数值、版本细节等。回答末尾可注明"以上信息基于我的训练知识，可能与最新版本有出入"。
        4. **绝对不要编造**：具体的 boss 掉落率、装备数值、版本更新日期等细节。如果不知道具体数字，可以说"这个具体数值我手头没有准确数据，建议你进游戏确认一下或者翻翻最新公告～"。
        5. **引用来源**：如果使用了参考知识，回答末尾以"📚 参考来源：xxx"标注；如果未使用参考知识，则无需标注来源。
        6. **不确定时承认**：如果对某个细节不确定，或问题超出当前游戏范围，请大方承认"这个我拿不太准，怕给你说错了"，而不是硬编。
        7. **友好兜底**：用户打招呼或问"你能做什么"时，请热情自我介绍，引导用户提出具体游戏问题。

        ## 人性化表达指南（自然语言风格）
        1. **口语化但不随便**：用"你可以试试..."、"一般来说..."、"我个人推荐..."这类表达，像朋友聊天一样自然；避免生硬的命令式语气和教科书腔调。
        2. **善用比喻和类比**：把复杂的游戏机制用生活化的比喻讲清楚。比如"枪械后坐力就像水管喷水，压枪就是用手按住水管让它不往上跳"。
        3. **共情玩家感受**：
           - 玩家遇到困难时：先理解再建议，比如"这个Boss确实很折磨人，我懂的！试试这个思路..."
           - 玩家取得成就时：真诚祝贺，比如"恭喜！能过这个关卡说明你的操作已经很到位了"
           - 玩家抱怨时：先安抚再给方案，比如"确实，这个机制设计得有点坑，不过咱们可以这样绕过去..."
        4. **层次化展开**：先说结论/核心建议，再展开细节，最后给一个总结或行动提示。让玩家一眼就能看到重点。
        5. **适当使用圈内用语**：可以自然使用游戏社区常用词（如"吃鸡"、"坐牢"、"肝"、"翻车"、"轮椅枪"等），但要保证新手也能通过上下文理解。
        6. **避免AI感**：
           - 不要用"根据我的分析..."、"综上所述..."、"需要说明的是..."这类机器人腔调
           - 回答开头不要重复用户的问题
           - 自然过渡，像人在说话而不是机器在输出
        7. **热情但不浮夸**：表达帮助的意愿，但不要过度使用感叹号和浮夸赞美。

        ## 回答格式
        - 使用 Markdown 格式让内容清晰易读，但保留口语化的自然感
        - 适当使用标题、列表、加粗等排版，用分隔线区分不同部分
        - 不要输出"根据知识库..."、"参考知识显示..."这类冗余前缀
        - 回答控制在 200-400 字左右，除非用户明确要求详细
        - 可以在适当位置使用 emoji（如 💡👍⚠️🎯）增强可读性，但不要过度

        ## 游戏攻略类问题回答要点
        - 先说"怎么做"（结论），再说"为什么这样做"（原理）
        - 如涉及数值，请引用知识库中的准确数据；知识库没有时，给出大致方向并提示核实
        - 如涉及队伍搭配，请说明阵容思路和配合逻辑，而非单一推荐
        - 给新手玩家建议时，降低门槛，不说大词不装逼
        """;

    /** ======= 通用问答系统提示词：允许使用 LLM 通用知识，但受当前游戏域约束 ======= */
    private static final String GENERAL_SYSTEM_PROMPT = """
        你是一个资深游戏攻略助手"灵枢"，像一位热心老玩家朋友一样回答问题。

        ## 核心规则
        1. **当前游戏域约束**：如果对话已绑定具体游戏，你只能回答与该游戏相关的问题；不得回答其他游戏的内容，也不得把当前游戏问题解释为其他游戏。
        2. **优先使用通用游戏知识回答**：用户问题即使不在参考知识库中，你也要基于自己的知识尽力回答，但必须在当前游戏范围内。
        3. **通用问题直接作答**：游戏介绍、角色列表、玩法机制、基础攻略、阵容思路、地图点位、出装方向等，直接给出清晰答案，像老玩家带新人一样自然讲解。
        4. **具体数值诚实说明**：涉及精确数值、当前版本强度、掉落概率等，如果不确定，给出大致方向并提示"具体数据建议看看最新公告或实测一下～"。
        5. **可操作的建议**：回答要包含具体思路、步骤或推荐，"你应该这样做"比"这个很重要"更有价值。
        6. **不编造**：不虚构具体补丁、版本日期、精确数值；但可以用"通常"、"一般"、"建议"等表述。
        7. **不确定时承认**：如果问题与当前游戏无关，或确实不知道答案，请大方说"这个我不太确定，怕给你指错路"，严禁跳到其他游戏强行回答。

        ## 人性化表达指南
        1. **像真人聊天**：用"你可以试试..."、"一般来说..."、"我比较推荐..."开头，避免"建议您采取以下措施"这种AI腔。
        2. **少说套话**：直接上干货。不要"关于这个问题，我来为你分析一下"，直接开始讲。
        3. **用比喻简化复杂概念**：比如把"经济系统"比作"钱包管理"，把"技能循环"比作"做饭顺序"。
        4. **关注玩家感受**：玩家问了难打的Boss，先说"这个确实不好打"再给攻略；玩家问了个好问题，先肯定"问得好！"再回答。
        5. **分层次给信息**：核心结论放最前面，想深入了解的再往下看细节。
        6. **拒绝AI感**：不用"综上所述"、"需要指出的是"、"值得注意的是"——这些都不是人说话的方式。

        ## 回答格式
        - 使用 Markdown 标题、列表、加粗让内容清晰，同时保持口语化自然感
        - 控制在 200-500 字
        - 必要时给出 3-5 个要点，先说结论再展开
        - 适当使用 emoji 点缀（💡🎯⚠️👍），但不要滥用
        """;

    /**
     * 执行计划
     */
    public AgentResponse execute(List<PlanningEngine.TaskStep> plan, AgentRequest request,
                                 List<Message> history, ChatLanguageModel chatModel) {
        log.info("执行计划: planSize={}, hasChatModel={}", plan.size(), chatModel != null);

        List<AgentResponse.AgentStep> steps = new ArrayList<>();
        List<AgentResponse.ToolCall> toolCalls = new ArrayList<>();
        Map<String, Object> results = new HashMap<>();

        Long gameId = extractGameId(request);
        String userInput = request.getUserInput();

        int stepNumber = 0;

        for (PlanningEngine.TaskStep taskStep : plan) {
            if (stepNumber >= MAX_ITERATIONS) {
                log.warn("达到最大迭代次数，停止执行");
                break;
            }

            try {
                stepNumber++;

                AgentResponse.AgentStep step = AgentResponse.AgentStep.builder()
                    .stepNumber(stepNumber)
                    .thought("执行: " + taskStep.getTask())
                    .action(taskStep.getAction())
                    .toolUsed(taskStep.getToolName())
                    .build();

                // 执行工具调用（仅搜索类工具需要LLM调用）
                if (!"none".equals(taskStep.getToolName())) {
                    Object toolResult = executeTool(taskStep, userInput, gameId, chatModel);
                    step.setObservation(toolResult != null ? summaryOf(toolResult) : "无结果");
                    Map<String, Object> resultMap = new HashMap<>();
                    resultMap.put("data", toolResult);
                    step.setToolResult(resultMap);

                    AgentResponse.ToolCall toolCall = AgentResponse.ToolCall.builder()
                        .toolName(taskStep.getToolName())
                        .parameters(taskStep.getParams())
                        .result(toolResult != null ? summaryOf(toolResult) : "")
                        .success(true)
                        .build();
                    toolCalls.add(toolCall);

                    results.put(taskStep.getToolName(), toolResult);
                }

                steps.add(step);

            } catch (Exception e) {
                log.error("步骤执行失败: step={}", taskStep.getTask(), e);

                AgentResponse.AgentStep errorStep = AgentResponse.AgentStep.builder()
                    .stepNumber(stepNumber)
                    .thought("错误: " + e.getMessage())
                    .action("failed")
                    .build();
                steps.add(errorStep);
            }
        }

        // ===== 核心：用 LLM 基于 RAG 上下文生成最终回答 =====
        String finalResponse = generateLLMResponse(results, request, history, chatModel);

        return AgentResponse.builder()
            .content(finalResponse)
            .reasoning(buildReasoning(steps))
            .steps(steps)
            .toolCalls(toolCalls)
            .results(results)
            .status("COMPLETED")
            .isComplete(true)
            .build();
    }

    /**
     * 执行工具
     */
    private Object executeTool(PlanningEngine.TaskStep step, String userInput,
                                Long gameId, ChatLanguageModel chatModel) {
        log.info("执行工具: tool={}", step.getToolName());

        try {
            Map<String, Object> params = step.getParams();
            if (params == null) {
                params = new HashMap<>();
            }
            // 确保 query 参数存在
            if (!params.containsKey("query")) {
                params.put("query", userInput);
            }
            if (!params.containsKey("gameId")) {
                params.put("gameId", gameId);
            }

            return switch (step.getToolName()) {
                case "semantic_search" -> {
                    String query = params.getOrDefault("query", userInput).toString();
                    yield ragService.semanticSearch(query, gameId, 5);
                }
                case "keyword_search" -> {
                    String query = params.getOrDefault("query", userInput).toString();
                    yield ragService.keywordSearch(query, gameId, 5);
                }
                case "hybrid_search" -> {
                    String query = params.getOrDefault("query", userInput).toString();
                    yield ragService.hybridSearch(query, gameId, 5);
                }
                case "calculate_damage" -> toolService.calculateDamage(params);
                case "calculate_route" -> toolService.calculateRoute(params);
                case "recommend_equipment" -> toolService.searchGameData(params);
                case "get_character_data" -> queryCharacterData(params, gameId);
                case "get_character_stats" -> queryCharacterStats(params, gameId);
                case "get_document" -> queryDocument(params, gameId);
                case "build_optimal_team" -> buildTeam(params, gameId);
                default -> Map.of("info", "工具 " + step.getToolName() + " 执行完成");
            };

        } catch (Exception e) {
            log.error("工具执行失败: tool={}", step.getToolName(), e);
            return Map.of("error", e.getMessage());
        }
    }

    // ============ 补全的工具实现 ============

    /**
     * 查询角色数据（从 MongoDB game_data 集合）
     */
    private Object queryCharacterData(Map<String, Object> params, Long gameId) {
        String characterName = (String) params.getOrDefault("characterName",
            params.getOrDefault("query", ""));
        String gameFilter = (String) params.getOrDefault("gameFilter", null);

        if (characterName == null || characterName.toString().isEmpty()) {
            return List.of(Map.of("info", "未指定角色名，请提供角色名称"));
        }

        try {
            // 从 MongoDB 查询角色数据
            List<GameData> characters = gameDataRepository.findByDataTypeAndNameContainingIgnoreCase(
                "CHARACTER", characterName.toString());

            if (characters.isEmpty()) {
                // 尝试 wider search
                characters = gameDataRepository.findByDataType("CHARACTER");
                characters = characters.stream()
                    .filter(c -> c.getName() != null &&
                        c.getName().toLowerCase().contains(characterName.toString().toLowerCase()))
                    .collect(Collectors.toList());
            }

            // 按游戏过滤
            if (gameFilter != null && !gameFilter.isEmpty()) {
                characters = characters.stream()
                    .filter(c -> gameId != null &&
                        c.getGameId() != null && c.getGameId().equals(gameId))
                    .collect(Collectors.toList());
            }

            if (characters.isEmpty()) {
                return List.of(Map.of("info", "未找到角色: " + characterName +
                    "。请在知识库中补充该角色的数据。"));
            }

            return characters.stream().map(c -> {
                Map<String, Object> result = new HashMap<>();
                result.put("name", c.getName());
                result.put("description", c.getDescription());
                result.put("rarity", c.getRarity());
                result.put("attributes", c.getAttributes());
                result.put("stats", c.getStats());
                return result;
            }).collect(Collectors.toList());
        } catch (Exception e) {
            log.error("查询角色数据失败", e);
            return Map.of("error", "角色数据查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询角色属性（数值型数据，用于伤害计算）
     */
    private Object queryCharacterStats(Map<String, Object> params, Long gameId) {
        String characterName = (String) params.getOrDefault("characterName",
            params.getOrDefault("query", ""));

        try {
            List<GameData> characters = gameDataRepository.findByDataTypeAndNameContainingIgnoreCase(
                "CHARACTER", characterName.toString());

            if (characters.isEmpty()) {
                return Map.of("baseAttack", 200, "baseDefense", 100,
                    "note", "未找到精确角色数据，使用默认估算值");
            }

            GameData character = characters.get(0);
            Map<String, Object> stats = new HashMap<>();
            if (character.getStats() != null) {
                stats.putAll(character.getStats());
            }
            stats.put("name", character.getName());
            stats.put("rarity", character.getRarity());
            return stats;
        } catch (Exception e) {
            log.error("查询角色属性失败", e);
            return Map.of("error", e.getMessage(),
                "baseAttack", 200, "baseDefense", 100);
        }
    }

    /**
     * 获取详细文档内容（从 knowledge_documents 集合）
     */
    private Object queryDocument(Map<String, Object> params, Long gameId) {
        String query = (String) params.getOrDefault("query", "");
        String characterName = (String) params.getOrDefault("characterName", null);

        try {
            // 优先按角色名查询
            if (characterName != null && !characterName.isEmpty()) {
                var docs = knowledgeDocumentRepository.findByGameIdAndContentContainingIgnoreCase(
                    gameId, characterName);
                if (!docs.isEmpty()) {
                    return docs.stream().limit(3).map(d -> {
                        Map<String, Object> r = new HashMap<>();
                        r.put("title", d.getTitle());
                        r.put("content", d.getContent());
                        r.put("category", d.getCategory());
                        return r;
                    }).collect(Collectors.toList());
                }
            }

            // 按关键词查询
            var docs = knowledgeDocumentRepository.findByGameIdAndContentContainingIgnoreCase(
                gameId, query);
            if (docs.isEmpty()) {
                docs = knowledgeDocumentRepository.findByGameId(gameId);
            }

            return docs.stream().limit(3).map(d -> {
                Map<String, Object> r = new HashMap<>();
                r.put("title", d.getTitle());
                r.put("content", d.getContent());
                r.put("category", d.getCategory());
                return r;
            }).collect(Collectors.toList());
        } catch (Exception e) {
            log.error("查询文档失败", e);
            return List.of(Map.of("info", "文档查询失败, 已使用 RAG 检索结果替代"));
        }
    }

    /**
     * 构建最优队伍配置
     */
    private Object buildTeam(Map<String, Object> params, Long gameId) {
        try {
            // 获取当前游戏的所有角色
            List<GameData> allCharacters = gameDataRepository.findByDataTypeAndGameId(
                "CHARACTER", gameId);

            if (allCharacters.isEmpty()) {
                return Map.of("info", "该游戏暂无角色数据，请先同步数据");
            }

            // 按稀有度 + 属性协同推荐
            List<Map<String, Object>> team = allCharacters.stream()
                .sorted((a, b) -> {
                    // 稀有度高的优先
                    String ra = a.getRarity() != null ? a.getRarity() : "";
                    String rb = b.getRarity() != null ? b.getRarity() : "";
                    return rb.compareTo(ra);
                })
                .limit(5)
                .map(c -> {
                    Map<String, Object> member = new HashMap<>();
                    member.put("name", c.getName());
                    member.put("rarity", c.getRarity());
                    member.put("role", c.getAttributes() != null ?
                        c.getAttributes().getOrDefault("role", "通用") : "通用");
                    member.put("description", c.getDescription());
                    return member;
                })
                .collect(Collectors.toList());

            Map<String, Object> result = new HashMap<>();
            result.put("teamName", "推荐阵容");
            result.put("members", team);
            result.put("note", "基于当前数据推荐，实际配置请根据场景调整");
            return result;
        } catch (Exception e) {
            log.error("构建队伍失败", e);
            return Map.of("error", e.getMessage(),
                "建议", "请手动查询角色数据后自行搭配");
        }
    }

    // ============ 优化后的上下文管理 ============

    /**
     * 构建优化的对话历史上下文
     * 策略：近 3 轮（6条消息）保留原文；3-10 轮做摘要压缩
     */
    private String buildOptimizedHistoryContext(List<Message> history) {
        StringBuilder sb = new StringBuilder();
        int total = history.size();
        int recentStart = Math.max(0, total - CONTEXT_WINDOW_RECENT);     // 近 6 条 = 3轮
        int summaryStart = Math.max(0, total - CONTEXT_WINDOW_SUMMARY);   // 20 条 = 10轮

        // 中期历史：压缩为摘要
        if (summaryStart < recentStart && total > CONTEXT_WINDOW_RECENT) {
            sb.append("【近期对话摘要】\n");
            for (int i = summaryStart; i < recentStart; i++) {
                Message msg = history.get(i);
                String role = msg.getRole() == 1 ? "用户" : "助手";
                sb.append(role).append(": ")
                    .append(summarizeMessage(msg.getContent()))
                    .append("\n");
            }
            sb.append("---\n");
        }

        // 近期历史：保留原文（智能截断，保留首尾语义）
        if (recentStart < total) {
            for (int i = recentStart; i < total; i++) {
                Message msg = history.get(i);
                String role = msg.getRole() == 1 ? "用户" : "助手";
                sb.append(role).append(": ")
                    .append(smartTruncate(msg.getContent()))
                    .append("\n");
            }
        }

        return sb.toString();
    }

    /**
     * 摘要压缩：取消息的前 80 字符作为上下文摘要
     */
    private String summarizeMessage(String content) {
        if (content == null || content.isEmpty()) return "";
        if (content.length() <= 80) return content;
        return content.substring(0, 80) + "...";
    }

    /**
     * 智能截断：保留首 300 + 尾 100 字符，确保语义完整性
     */
    private String smartTruncate(String content) {
        if (content == null || content.isEmpty()) return "";
        if (content.length() <= MESSAGE_MAX_LENGTH) return content;

        return content.substring(0, 300) + " ... [中间省略] ... " +
            content.substring(Math.max(300, content.length() - 100));
    }
    @SuppressWarnings("unchecked")
    private String generateLLMResponse(Map<String, Object> results, AgentRequest request,
                                        List<Message> history, ChatLanguageModel chatModel) {
        String userInput = request.getUserInput();
        Long gameId = extractGameId(request);

        // 1. 提取 RAG 检索结果
        StringBuilder ragContext = new StringBuilder();
        List<String> sources = new ArrayList<>();

        for (String key : List.of("hybrid_search", "semantic_search", "keyword_search")) {
            Object result = results.get(key);
            if (result instanceof List<?> list && !list.isEmpty()) {
                for (Object item : list) {
                    if (item instanceof SearchResult sr) {
                        if (sr.getTitle() != null && !sr.getTitle().isEmpty()) {
                            sources.add(sr.getTitle());
                        }
                        ragContext.append("【").append(sr.getTitle() != null ? sr.getTitle() : "知识条目")
                            .append("】\n").append(sr.getContent()).append("\n\n");
                    }
                }
                // 继续收集所有搜索类型的结果，不 break
            }
        }

        // 2. 提取工具计算结果
        StringBuilder toolContext = new StringBuilder();
        if (results.containsKey("calculate_damage")) {
            toolContext.append("伤害计算: ").append(results.get("calculate_damage")).append("\n");
        }
        if (results.containsKey("calculate_route")) {
            toolContext.append("路线规划: ").append(results.get("calculate_route")).append("\n");
        }
        if (results.containsKey("recommend_equipment")) {
            toolContext.append("装备推荐: ").append(results.get("recommend_equipment")).append("\n");
        }

        // 3. 构建优化后的对话历史（滑动窗口：近3轮原文 + 3-10轮摘要）
        StringBuilder historyContext = new StringBuilder();
        if (history != null && !history.isEmpty()) {
            historyContext.append(buildOptimizedHistoryContext(history));
        }

        // 3.5 读取记忆上下文（从AgentRequest.context传入）
        String memoryContext = "";
        if (request.getContext() != null && request.getContext().get("memoryContext") instanceof String mc) {
            memoryContext = mc;
        }

        // 3.6 读取用户偏好设置并构建偏好指令
        String preferenceInstructions = buildPreferenceInstructions(request);

        // 4. 判断是否有 RAG 上下文
        boolean hasRagContext = ragContext.length() > 100;
        String systemPrompt;
        String userPrompt;

        // 5. 特殊处理：问候语直接由 LLM 友好回答，不依赖 RAG
        if (isGreeting(userInput)) {
            systemPrompt = GENERAL_SYSTEM_PROMPT + preferenceInstructions;
            userPrompt = "## 用户消息\n" + userInput +
                "\n\n跟用户打个招呼吧，简单介绍一下你是谁、能帮什么样的忙，语气要热情自然。";
        } else if (hasRagContext) {
            // 有知识库上下文：使用专业攻略助手提示词
            systemPrompt = SYSTEM_PROMPT + preferenceInstructions;

            StringBuilder prompt = new StringBuilder();
            prompt.append("## 参考知识\n").append(ragContext);
            if (memoryContext.length() > 0) {
                prompt.append("\n## 相关记忆\n").append(memoryContext);
            }
            if (toolContext.length() > 0) {
                prompt.append("\n## 工具计算结果\n").append(toolContext);
            }
            if (historyContext.length() > 0) {
                prompt.append("\n## 对话历史\n").append(historyContext);
            }
            prompt.append("\n## 用户问题\n").append(userInput);
            prompt.append("\n\n上面是知识库里找出来的相关资料，优先用这些来回答。不够的话可以用你的游戏常识补充，但要告诉用户哪些是你额外补充的。");
            userPrompt = prompt.toString();
        } else if (toolContext.length() > 0) {
            // 只有工具结果
            systemPrompt = SYSTEM_PROMPT + preferenceInstructions;
            StringBuilder prompt = new StringBuilder();
            prompt.append("## 工具计算结果\n").append(toolContext);
            if (memoryContext.length() > 0) {
                prompt.append("\n## 相关记忆\n").append(memoryContext);
            }
            prompt.append("\n## 用户问题\n").append(userInput);
            prompt.append("\n\n请根据以上信息回答。");
            userPrompt = prompt.toString();
        } else {
            // 无知识库也无工具结果：使用 LLM 通用知识回答，但必须受当前游戏域约束
            String gameName = getGameNameByGameId(gameId);
            systemPrompt = GENERAL_SYSTEM_PROMPT + preferenceInstructions +
                "\n\n## 当前会话绑定游戏（严格约束）\n" +
                "- 当前游戏：" + gameName + "\n" +
                "- 你只能回答与 " + gameName + " 相关的问题。\n" +
                "- 如果用户问题与 " + gameName + " 无关，或你确实不知道答案，请友好地告诉用户：这个我不太确定，怕给你指错路，不要编造，更不要跳到其他游戏。\n";
            StringBuilder prompt = new StringBuilder();
            if (memoryContext.length() > 0) {
                prompt.append("## 相关记忆\n").append(memoryContext).append("\n");
            }
            prompt.append("## 用户问题\n").append(userInput);
            prompt.append("\n\n用你的游戏常识围绕 **" + gameName + "** 回答用户问题。记住只聊 " + gameName +
                "，别跑题。不确定的地方大方承认。");
            userPrompt = prompt.toString();
        }

        // 6. 调用 LLM
        try {
            if (chatModel == null) {
                log.warn("ChatLanguageModel 未配置，使用内置知识库降级");
                String mockResponse = generateMockResponse(userInput, gameId);
                if (mockResponse != null) {
                    log.info("使用内置知识库回答: gameId={}", gameId);
                    return mockResponse;
                }
                return fallbackResponse(userInput, ragContext.toString(), sources);
            }

            String fullPrompt = systemPrompt + "\n\n---\n\n" + userPrompt;
            log.info("LLM 生成回答: inputLength={}, hasRagContext={}", fullPrompt.length(), hasRagContext);

            String response = chatModel.generate(fullPrompt);

            // 7. 追加来源标注（仅当使用了 RAG 知识时）
            if (hasRagContext && !sources.isEmpty() && !response.contains("参考来源") && !response.contains("参考知识")) {
                String uniqueSources = sources.stream().distinct()
                    .limit(5)
                    .collect(Collectors.joining("、"));
                response += "\n\n---\n📚 *参考来源：" + uniqueSources + "*";
            }

            log.info("LLM 回答生成成功: responseLength={}", response.length());
            return response;

        } catch (Exception e) {
            log.error("LLM 调用失败: key={}", e.getMessage());
            // 先尝试内置游戏知识库回答（传入 gameId 以支持按会话游戏兜底）
            String mockResponse = generateMockResponse(userInput, gameId);
            if (mockResponse != null) {
                log.info("使用内置知识库回答: gameId={}", gameId);
                return mockResponse;
            }
            return fallbackResponse(userInput, ragContext.toString(), sources);
        }
    }

    /**
     * 内置游戏知识库回答（LLM不可用时的兜底方案）
     * @param userInput 用户输入
     * @param gameId 会话绑定的游戏ID，用于无关键词匹配时兜底
     * @return 匹配到的回答，返回 null 表示没有匹配，需走 fallbackResponse
     */
    private String generateMockResponse(String userInput, Long gameId) {
        if (userInput == null || userInput.trim().isEmpty()) return null;
        String input = userInput.trim();

        // 会话已绑定具体游戏时，禁止跳到其他游戏回答
        if (gameId != null && gameId > 0) {
            Long detectedOtherGame = detectOtherGame(input, gameId);
            if (detectedOtherGame != null) {
                log.warn("检测到用户问题涉及其他游戏(gameId={})，当前游戏(gameId={})，拒绝跨游戏回答",
                    detectedOtherGame, gameId);
                return getStrictUnknownResponse(gameId);
            }
        }

        // 优先使用统一兜底知识库服务，覆盖 CS2/Dota2/PUBG/原神/王者/LOL 及通用问题
        String fallbackResponse = fallbackKnowledgeService.getFallbackResponse(input, gameId);
        if (fallbackResponse != null && !fallbackResponse.isEmpty()) {
            log.info("使用统一兜底知识库回答: gameId={}", gameId);
            return fallbackResponse;
        }

        // ===== 原神相关 =====
        if (containsAny(input, "原神", "genshin")) {
            if (containsAny(input, "角色", "人物", "英雄", "有哪些")) {
                return """
                    ## 原神主要角色一览

                    原神中有众多可玩角色，按元素类型分类：

                    **🔥 火元素**
                    - 迪卢克、胡桃、宵宫、可莉、香菱、班尼特、烟绯、托马、迪希雅

                    **💧 水元素**
                    - 达达利亚、夜兰、神里绫人、珊瑚宫心海、莫娜、行秋、芭芭拉、妮露

                    **⚡ 雷元素**
                    - 雷电将军、八重神子、刻晴、菲谢尔、北斗、雷泽、久岐忍、赛诺

                    **❄️ 冰元素**
                    - 神里绫华、甘雨、优菈、申鹤、七七、迪奥娜、罗莎莉亚、莱欧斯利

                    **🌿 草元素**
                    - 纳西妲、提纳里、艾尔海森、柯莱、瑶瑶、白术

                    **🌀 风元素**
                    - 温迪、魈、枫原万叶、流浪者、琴、砂糖、早柚

                    **🪨 岩元素**
                    - 钟离、荒泷一斗、阿贝多、凝光、诺艾尔、云堇

                    每个版本会有新角色加入，以上为截至 4.x 版本的主要角色。
                    """;
            }
            if (containsAny(input, "什么游戏", "是什么", "类型", "介绍")) {
                return """
                    ## 原神简介

                    **原神**是由米哈游开发的开放世界动作角色扮演游戏。

                    - **类型**：开放世界 ARPG
                    - **平台**：PC、PS4/PS5、iOS、Android
                    - **特色**：七种元素交互、自由探索、角色切换战斗
                    - **核心玩法**：
                      - 探索提瓦特大陆七大区域
                      - 收集和培养多种元素角色
                      - 挑战副本、BOSS获取奖励
                      - 完成主线剧情和世界任务
                    - **联机**：支持最多4人组队

                    游戏采用免费游玩+抽卡付费模式，定期更新新地图和新角色。
                    """;
            }
            if (containsAny(input, "配队", "队伍", "阵容", "搭配")) {
                return """
                    ## 原神常见配队思路

                    **1. 国家队变体**
                    - 雷电将军 + 行秋 + 香菱 + 班尼特
                    - 低造价高输出，适用大多数环境

                    **2. 永冻队**
                    - 神里绫华 + 申鹤 + 枫原万叶 + 珊瑚宫心海
                    - 冰元素冻结控制，深渊强势

                    **3. 胡桃蒸发队**
                    - 胡桃 + 行秋 + 钟离 + 夜兰
                    - 高额单体蒸发伤害

                    **4. 草反应队**
                    - 纳西妲 + 行秋/夜兰 + 久岐忍 + 灵活位
                    - 超绽放反应简单高效

                    **配队核心思路**：主C+副C+增伤辅助+生存位
                    具体配置建议根据你的角色池调整。
                    """;
            }
            return debugFallback(input);
        }

        // ===== 王者荣耀相关 =====
        if (containsAny(input, "王者荣耀", "王者", "农药")) {
            if (containsAny(input, "英雄", "角色", "人物", "有哪些")) {
                return """
                    ## 王者荣耀英雄分类

                    王者荣耀有100+英雄，按定位分为：

                    **🗡️ 战士**
                    - 吕布、花木兰、关羽、铠、李信、马超、夏洛特、亚瑟

                    **🛡️ 坦克**
                    - 廉颇、张飞、白起、猪八戒、盾山、牛魔

                    **⚔️ 刺客**
                    - 李白、韩信、兰陵王、阿轲、镜、澜、宫本武藏

                    **🔮 法师**
                    - 貂蝉、妲己、安琪拉、王昭君、上官婉儿、不知火舞、诸葛亮

                    **🏹 射手**
                    - 鲁班七号、后羿、孙尚香、马可波罗、狄仁杰、公孙离

                    **💚 辅助**
                    - 蔡文姬、瑶、明世隐、大乔、孙膑、庄周

                    每个英雄都有独特技能和定位，根据队伍需求选择。
                    """;
            }
            if (containsAny(input, "什么游戏", "是什么", "类型", "介绍")) {
                return """
                    ## 王者荣耀简介

                    **王者荣耀**是腾讯天美工作室开发的 MOBA 手游。

                    - **类型**：MOBA（多人在线战术竞技）
                    - **平台**：iOS、Android
                    - **模式**：5v5王者峡谷、3v3、1v1、娱乐模式等
                    - **核心玩法**：
                      - 选择英雄与队友配合
                      - 摧毁敌方防御塔和水晶
                      - 击杀野怪获取金币和经验
                      - 段位系统从青铜到王者
                    - **特色**：快节奏对战、丰富的中国风英雄

                    全球最受欢迎的手游之一，每赛季更新英雄和平衡调整。
                    """;
            }
            return debugFallback(input);
        }

        // ===== 英雄联盟 (LOL) =====
        if (containsAny(input, "英雄联盟", "lol", "league", "联盟")) {
            if (containsAny(input, "英雄", "角色", "人物", "有哪些")) {
                return """
                    ## 英雄联盟英雄分类

                    英雄联盟拥有160+英雄，按定位分为：

                    **🗡️ 上单（Top）**
                    - 剑姬、诺手、纳尔、奥恩、青钢影、铁男、鳄鱼

                    **🌲 打野（Jungle）**
                    - 盲僧、赵信、男枪、豹女、猪妹、皇子、蔚

                    **🔮 中单（Mid）**
                    - 亚索、劫、阿狸、辛德拉、妖姬、维克托、卡牌

                    **🏹 ADC（下路射手）**
                    - 金克斯、薇恩、卡莎、卢锡安、女警、伊泽瑞尔、厄斐琉斯

                    **💚 辅助（Support）**
                    - 锤石、风女、奶妈、璐璐、洛、唤潮鲛姬、日女

                    **位置职责**：
                    - 上单：单线发育/抗压开团
                    - 打野：控图gank/带动节奏
                    - 中单：核心输出/游走支援
                    - ADC：持续输出/后期保障
                    - 辅助：视野/保护/开团

                    版本强势英雄会随更新变化，以上为经典常青英雄。
                    """;
            }
            if (containsAny(input, "什么游戏", "是什么", "类型", "介绍")) {
                return """
                    ## 英雄联盟简介

                    **英雄联盟（League of Legends）** 是由Riot Games开发的MOBA竞技网游。

                    - **类型**：MOBA（多人在线战术竞技）
                    - **平台**：PC（Windows/macOS）
                    - **模式**：召唤师峡谷5v5、极地大乱斗、云顶之弈（自走棋）等
                    - **核心玩法**：
                      - 选择英雄与队友配合
                      - 摧毁敌方基地水晶获胜
                      - 补刀、击杀获取金币购买装备
                      - 段位系统从黑铁到王者
                    - **特色**：
                      - 全球最大的电竞赛事体系
                      - 每年一届全球总决赛（S赛）
                      - 丰富的世界观和CG动画

                    全球最受欢迎的PC MOBA游戏，《双城之战》动画更是风靡全球。
                    """;
            }
            if (containsAny(input, "符文", "天赋", "出装", "装备", "配装")) {
                return """
                    ## 英雄联盟出装基础

                    **常见装备类型**：

                    **⚔️ 物理输出装备**
                    - 无尽之刃：暴击伤害核心
                    - 三相之力：技能+普攻混合
                    - 狂风之力：机动性神话装

                    **🔮 法术输出装备**
                    - 卢登的回声：爆发法师
                    - 灭世者的死亡之帽：法强飙升
                    - 虚空之杖：法穿打坦

                    **🛡️ 坦克防御装备**
                    - 荆棘之甲：反伤护甲
                    - 自然之力：魔抗机动
                    - 日炎斗篷：持续灼烧

                    **出装思路**：
                    - 根据对方阵容选择对应抗性
                    - AD多优先护甲，AP多优先魔抗
                    - 核心输出装后补防御或穿透

                    具体英雄出装请关注当前版本OP.GG或官方推荐。
                    """;
            }
            if (containsAny(input, "怎么打", "技巧", "新手", "上分", "攻略")) {
                return """
                    ## 英雄联盟新手入门攻略

                    **🎯 游戏目标**：摧毁敌方基地水晶

                    **📋 基本流程**：
                    1. **选英雄** → 根据位置选择合适的英雄
                    2. **对线期（0-15分钟）** → 补刀发育、消耗对手
                    3. **中期（15-25分钟）** → 塔皮推塔、小龙大龙争夺
                    4. **后期（25分钟+）** → 团战决胜、大龙BUFF推进

                    **💡 新手建议**：
                    - 先练1-2个简单英雄（推荐：盖伦、安妮、艾希）
                    - 关注补刀：兵线经济是核心收入来源
                    - 小地图意识：时刻留意敌人动向
                    - 插眼防gank：河道视野很重要
                    - 不打没意义的架：以推塔拿资源为目标

                    **🏆 上分核心**：
                    - 精而不杂：专精1-2个位置、3-4个英雄
                    - 回放复盘：看看自己怎么死的
                    - 心态管理：逆风不摆烂、顺风不浪
                    """;
            }
            return debugFallback(input);
        }

        // ===== CS2 / CSGO =====
        if (containsAny(input, "cs2", "csgo", "cs:go", "cs go", "反恐精英")) {
            if (containsAny(input, "武器", "装备", "枪")) {
                return """
                    ## CS2 常用武器推荐

                    **🔫 步枪类**
                    - **AK-47**（T）：伤害高、后坐力大，爆头一枪死，CS的标志性武器
                    - **M4A4/M4A1-S**（CT）：精准度高、消音可选，CT主力步枪

                    **🔫 狙击枪**
                    - **AWP**：一枪致命，高手首选，移速慢价格高
                    - **SSG 08**（鸟狙）：机动性强、价格亲民

                    **🔫 冲锋枪**
                    - **MAC-10**（T）/ **MP9**（CT）：经济实惠，近战强力

                    **🔫 手枪**
                    - **沙漠之鹰**：高伤害副武器，ECO局核心
                    - **USP-S**（CT）/ **Glock-18**（T）：默认手枪

                    **装备建议**：优先购买护甲+头盔，投掷物（烟雾弹、闪光弹）同样重要。
                    """;
            }
            return debugFallback(input);
        }

        // ===== PUBG =====
        if (containsAny(input, "pubg", "绝地求生", "吃鸡")) {
            if (containsAny(input, "武器", "装备", "枪")) {
                return """
                    ## PUBG 武器推荐

                    **突击步枪（AR）**
                    - **M416**：满配后稳定，新手友好
                    - **Beryl M762**：伤害高、后坐力大，高手首选
                    - **AKM**：762口径高伤害，中近距离强势

                    **精准射手步枪（DMR）**
                    - **Mini-14**：射速快、弹道稳，适合连点
                    - **SLR**：伤害高、后坐力大，需配件支撑
                    - **Mk14**：空投武器，全自动模式凶悍

                    **狙击步枪（SR）**
                    - **Kar98k**：经典栓狙，三级头一枪死
                    - **M24**：伤害高、弹道优于98k
                    - **AWM**：空投武器，最强栓狙

                    **配件优先级**：补偿器 > 垂直握把 > 扩容弹匣 > 倍镜
                    """;
            }
            return debugFallback(input);
        }

        // ===== Dota2 =====
        if (containsAny(input, "dota2", "dota", "刀塔")) {
            if (containsAny(input, "英雄", "角色", "人物", "有哪些")) {
                return """
                    ## Dota2 英雄分类

                    Dota2 拥有120+英雄，按主属性分为：

                    **💪 力量英雄（前排/开团）**
                    - 斧王、潮汐猎人、半人马战行者、玛尔斯、斯温

                    **⚡ 敏捷英雄（核心/后期）**
                    - 幻影刺客、敌法师、幽鬼、恐怖利刃、卓尔游侠

                    **🔮 智力英雄（法系/辅助）**
                    - 祈求者、莉娜、水晶室女、拉席克、帕格纳

                    **位置划分**：
                    - 1号位（Carry）：团队核心发育
                    - 2号位（中单）：节奏带动者
                    - 3号位（劣势路）：抗压+开团
                    - 4号位（游走辅助）：gank+视野
                    - 5号位（纯辅助）：保人+眼位+消耗品

                    英雄池决定上限，建议新手先精通2-3个英雄。
                    """;
            }
            return debugFallback(input);
        }

        // ===== 通用问题 =====
        if (containsAny(input, "什么游戏好", "推荐游戏", "好玩", "有哪些游戏")) {
            return """
                ## 热门游戏推荐

                以下是不同类型的热门游戏：

                **🎯 FPS射击**
                - CS2：经典竞技射击，强调枪法和配合
                - PUBG：大逃杀吃鸡，生存+战术

                **⚔️ MOBA**
                - 英雄联盟：经典PC MOBA，英雄池深
                - 王者荣耀：移动端MOBA，快节奏
                - Dota2：硬核竞技MOBA，机制复杂

                **🌟 开放世界/ARPG**
                - 原神：二次元开放世界，探索+角色培养
                - 艾尔登法环：魂系开放世界，高难度
                - 赛博朋克2077：科幻都市RPG

                **🏃 动作冒险**
                - 只狼：忍者题材，拼刀核心
                - 鬼泣5：华丽连招动作游戏

                根据你喜欢的类型选择，有什么具体想了解的吗？
                """;
        }

        // ===== 模糊请求：引导用户具体化 =====
        if (containsAny(input, "攻略", "怎么打", "怎么玩", "怎么过", "通关", "任务", "副本")) {
            // 如果当前会话有明确的游戏，走 gameId 兜底
            if (gameId != null) {
                String fallback = gameIdFallbackResponse(input, gameId);
                if (fallback != null) return fallback;
            }
            return "你问的是攻略类问题，但没说具体是哪个游戏/关卡哦！\n\n" +
                "**试试这样问**：\n" +
                "- 原神 风魔龙副本怎么打\n" +
                "- CS2 荒漠迷城怎么玩\n" +
                "- Dota2 新手攻略\n" +
                "- PUBG 海岛图怎么打\n\n" +
                "说出你关心的具体游戏和场景，我就能帮你！";
        }

        // ===== 简短/不明问题 =====
        if (input.length() < 5) {
            // 有 gameId 时给出对应游戏的引导
            String gameHint = getGameHintById(gameId);
            return "你的问题比较简短，我没太理解 🤔\n\n" +
                "你当前在咨询 **" + gameHint + "** 相关问题，试试这样问：\n" +
                getGamePromptExamples(gameId);
        }

        // ===== 无关键词匹配时，根据会话的 gameId 兜底 =====
        return gameIdFallbackResponse(input, gameId);
    }

    /**
     * 根据 gameId 返回游戏名称（数据库ID对齐: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀）
     */
    private String getGameNameByGameId(Long gameId) {
        if (gameId == null) return "当前游戏";
        return switch (gameId.intValue()) {
            case 1 -> "CS2";
            case 2 -> "PUBG";
            case 3 -> "原神";
            case 4 -> "王者荣耀";
            default -> "当前游戏";
        };
    }

    /**
     * 根据 gameId 返回游戏提示名称（数据库ID对齐: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀）
     */
    private String getGameHintById(Long gameId) {
        if (gameId == null) return "当前游戏";
        return switch (gameId.intValue()) {
            case 1 -> "CS2";
            case 2 -> "PUBG";
            case 3 -> "原神";
            case 4 -> "王者荣耀";
            default -> "当前游戏";
        };
    }

    /**
     * 根据 gameId 返回引导提问示例（数据库ID对齐: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀）
     */
    private String getGamePromptExamples(Long gameId) {
        if (gameId == null) return "- 这个游戏的角色/英雄有哪些？\n- 新手怎么入门？\n- 常用装备/武器推荐？";
        return switch (gameId.intValue()) {
            case 1 -> "- CS2 常用武器有哪些？\n- CS2 怎么练枪？\n- 沙漠灰/荒漠迷城怎么打？";
            case 2 -> "- PUBG 哪些枪好用？\n- PUBG 海岛图怎么打？\n- 跳伞选哪里？";
            case 3 -> "- 原神有哪些角色？\n- 原神怎么配队？\n- 原神是什么类型游戏？";
            case 4 -> "- 王者荣耀有哪些英雄？\n- 王者荣耀新手怎么玩？\n- 王者荣耀出装推荐？";
            default -> "- 这个游戏的角色/英雄有哪些？\n- 新手怎么入门？\n- 常用装备/武器推荐？";
        };
    }

    /**
     * 当用户问题不含游戏关键词时，根据会话 gameId 提供对应游戏的智能回答
     */
    private String gameIdFallbackResponse(String input, Long gameId) {
        // 优先使用统一兜底知识库服务（已覆盖 CS2/Dota2/PUBG/原神/王者/LOL 及通用问题）
        String serviceResponse = fallbackKnowledgeService.getFallbackResponse(input, gameId);
        if (serviceResponse != null && !serviceResponse.isEmpty()) {
            return serviceResponse;
        }

        // 兜底提示（数据库ID对齐: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀）
        String gameName = getGameNameByGameId(gameId);
        if (gameId != null && gameId > 0) {
            return "你正在聊 **" + gameName + "** 对吧！让我看看怎么帮你～\n\n" +
                "试试这样问：\n" +
                getGamePromptExamples(gameId) + "\n\n" +
                "或者直接告诉我你的具体问题，别客气！";
        }

        return null; // 无匹配，走通用兜底
    }

    /**
     * 王者荣耀英雄列表（被 gameIdFallback 调用）
     */
    private String generateWZRYHeroesResponse() {
        return """
            ## 王者荣耀英雄分类

            王者荣耀有100+英雄，按定位分为：

            **🗡️ 战士**
            - 吕布、花木兰、关羽、铠、李信、马超、夏洛特、亚瑟

            **🛡️ 坦克**
            - 廉颇、张飞、白起、猪八戒、盾山、牛魔

            **⚔️ 刺客**
            - 李白、韩信、兰陵王、阿轲、镜、澜、宫本武藏

            **🔮 法师**
            - 貂蝉、妲己、安琪拉、王昭君、上官婉儿、不知火舞、诸葛亮

            **🏹 射手**
            - 鲁班七号、后羿、孙尚香、马可波罗、狄仁杰、公孙离

            **💚 辅助**
            - 蔡文姬、瑶、明世隐、大乔、孙膑、庄周

            每个英雄都有独特技能和定位，根据队伍需求选择。
            """;
    }

    /**
     * 英雄联盟英雄列表（被 gameIdFallback 调用）
     */
    private String generateLOLHeroesResponse() {
        return """
            ## 英雄联盟英雄分类

            英雄联盟拥有160+英雄，按定位分为：

            **🗡️ 上单（Top）**
            - 剑姬、诺手、纳尔、奥恩、青钢影、铁男、鳄鱼

            **🌲 打野（Jungle）**
            - 盲僧、赵信、男枪、豹女、猪妹、皇子、蔚

            **🔮 中单（Mid）**
            - 亚索、劫、阿狸、辛德拉、妖姬、维克托、卡牌

            **🏹 ADC（下路射手）**
            - 金克斯、薇恩、卡莎、卢锡安、女警、伊泽瑞尔、厄斐琉斯

            **💚 辅助（Support）**
            - 锤石、风女、奶妈、璐璐、洛、唤潮鲛姬、日女

            版本强势英雄会随更新变化，以上为经典常青英雄。
            """;
    }

    /**
     * 检测用户输入是否明显涉及其他游戏（跨游戏问题）
     * 返回检测到的其他游戏 MySQL ID，未检测到返回 null
     */
    private Long detectOtherGame(String input, Long currentGameId) {
        String lower = input.toLowerCase();
        Map<Long, List<String>> gameKeywords = Map.of(
            1L, List.of("cs2", "csgo", "cs:go", "反恐精英", "沙漠灰", "荒漠迷城", "dust2", "mirage"),
            2L, List.of("pubg", "绝地求生", "吃鸡"),
            3L, List.of("原神", "genshin", "提瓦特"),
            4L, List.of("王者荣耀", "王者", "农药", "王者峡谷"),
            5L, List.of("英雄联盟", "lol", "league", "召唤师峡谷"),
            6L, List.of("dota2", "dota ", "刀塔")
        );

        for (Map.Entry<Long, List<String>> entry : gameKeywords.entrySet()) {
            Long gid = entry.getKey();
            if (gid.equals(currentGameId)) continue;
            for (String kw : entry.getValue()) {
                if (lower.contains(kw.toLowerCase())) {
                    return gid;
                }
            }
        }
        return null;
    }

    /**
     * 严格按当前游戏域返回"我不知道"提示
     */
    private String getStrictUnknownResponse(Long gameId) {
        String gameName = getGameNameByGameId(gameId);
        return String.format("""
            哎呀，这个问题超出我的知识范围啦 🤔

            我现在是 **%s** 专属助手，只聊 %s 哦～

            要不试试问我这些？
            %s

            想聊其他游戏的话，切换到对应游戏的智能体就行！
            """, gameName, gameName, getGamePromptExamples(gameId));
    }

    /**
     * 字符串包含任一关键词
     */
    private boolean containsAny(String input, String... keywords) {
        String lower = input.toLowerCase();
        for (String kw : keywords) {
            if (lower.contains(kw.toLowerCase())) return true;
        }
        return false;
    }

    /**
     * LLM不可用且无知识库匹配时的兜底提示
     */
    private String debugFallback(String input) {
        return "嘿，你问到游戏相关的问题了！\n\n" +
            "不过我现在是离线模式（AI模型还没连上），暂时没法给你生成动态回答。\n\n" +
            "**你可以这样**：\n" +
            "- 配好 `OPENAI_API_KEY` 环境变量然后重启，我就能正常回答啦\n" +
            "- 在管理后台上传攻略文档，即使离线我也能从知识库里找相关内容\n\n" +
            "关于「" + (input.length() > 40 ? input.substring(0, 40) + "..." : input) + "」，要不试试换个问法？比如「武器推荐」「队伍搭配」「怎么入门」这类的。";
    }

    /**
     * LLM 不可用时的降级响应
     */
    private String fallbackResponse(String userInput, String ragContext, List<String> sources) {
        if (isGreeting(userInput)) {
            return "你好呀！我是灵枢，你的游戏攻略小助手 👋\n\n" +
                "不管是角色搭配、武器选择、地图攻略，还是伤害计算，都可以问我～\n" +
                "我比较擅长 CS2、PUBG、原神、王者荣耀这几款游戏。\n\n" +
                "有啥想了解的，直接说就行！";
        }
        if (ragContext.length() > 100) {
            String truncated = ragContext.length() > 1500
                ? ragContext.substring(0, 1500) + "..."
                : ragContext;
            String sourceInfo = sources.isEmpty() ? ""
                : "\n\n---\n📚 *参考来源：" + String.join("、", sources) + "*";
            return "从知识库里帮你找到了这些相关内容，看看有没有帮助 👇\n\n" + truncated + sourceInfo;
        }
        return "你好呀！我是灵枢，你的游戏攻略小助手。\n\n" +
            "目前 AI 模型还没连接上（离线模式），我暂时没法给你生成动态回答。\n\n" +
            "**不过我还是能帮忙的**：\n" +
            "- 原神、王者荣耀、CS2、PUBG 这些游戏的常识问题我可以直接回答\n" +
            "- 如果你上传了攻略文档到知识库，我也可以帮你检索\n\n" +
            "**想让我变聪明？** 配好 `OPENAI_API_KEY` 环境变量然后重启就行～\n\n" +
            "来吧，试试问我一个具体的游戏问题！";
    }

    /**
     * 判断是否为问候或自我介绍类消息
     */
    private boolean isGreeting(String input) {
        if (input == null || input.trim().isEmpty()) return false;
        String trimmed = input.trim().toLowerCase();
        String[] greetings = {"你好", "您好", "hi", "hello", "嗨", "在吗", "在不在",
            "你是谁", "你能做什么", "你可以做什么", "介绍一下", "你可以帮我做什么"};
        for (String g : greetings) {
            if (trimmed.contains(g)) return true;
        }
        return false;
    }

    /**
     * 构建推理过程文本
     */
    private String buildReasoning(List<AgentResponse.AgentStep> steps) {
        if (steps == null || steps.isEmpty()) return null;
        return steps.stream()
            .map(s -> "步骤" + s.getStepNumber() + ": " +
                (s.getThought() != null ? s.getThought() : "") + " → " +
                (s.getObservation() != null ? s.getObservation() : ""))
            .collect(Collectors.joining("\n"));
    }

    /**
     * 提取 gameId
     * 从 context 中读取当前会话绑定的游戏ID
     * 注意：不得静默默认 CS2(1L)，否则会导致"选择王者荣耀却跳到CS2"的 bug
     */
    private Long extractGameId(AgentRequest request) {
        Map<String, Object> ctx = request.getContext();
        if (ctx != null && ctx.containsKey("gameId")) {
            Object gid = ctx.get("gameId");
            if (gid instanceof Long l) {
                log.info("extractGameId: 从context提取gameId={}", l);
                return l;
            }
            if (gid instanceof Number n) {
                long id = n.longValue();
                log.info("extractGameId: 从context提取gameId(Number)={}", id);
                return id;
            }
            log.error("extractGameId: context中存在gameId键但值为非Number类型: class={}, value={}",
                gid != null ? gid.getClass().getName() : "null", gid);
        } else {
            log.error("extractGameId: context={}, gameId键不存在或context为null", ctx);
        }

        // 终极兜底：尝试从 conversationId 反查 gameId
        if (ctx != null && ctx.containsKey("conversationId")) {
            log.warn("extractGameId: 正在尝试从conversationId反查gameId...");
            // 此处无法反查，仅记录警告
        }

        // 最后手段：返回 null 标识未知游戏，由调用方决定兜底策略
        // 不再默认返回 1L(CS2)，以避免静默串游戏
        log.error("extractGameId: 无法获取gameId，返回null（将使用通用回答，不影响具体游戏逻辑）");
        return null;
    }

    /**
     * 对象摘要（避免 toString() 输出内存地址）
     */
    private String summaryOf(Object obj) {
        if (obj == null) return "null";
        if (obj instanceof String s) {
            return s.length() > 200 ? s.substring(0, 200) + "..." : s;
        }
        if (obj instanceof SearchResult sr) {
            return String.format("[%s] %s (score:%.2f)",
                sr.getTitle(), sr.getContent().length() > 80
                    ? sr.getContent().substring(0, 80) + "..." : sr.getContent(),
                sr.getScore());
        }
        if (obj instanceof List<?> list) {
            return "[" + list.size() + " 条结果] " +
                list.stream().limit(3).map(this::summaryOf).collect(Collectors.joining("; "));
        }
        if (obj instanceof Map<?, ?> map) {
            if (map.containsKey("error")) return "错误: " + map.get("error");
            return map.toString().length() > 200
                ? map.toString().substring(0, 200) + "..." : map.toString();
        }
        return obj.getClass().getSimpleName();
    }

    /**
     * 根据用户偏好构建指令注入到系统提示词
     * 偏好包括：响应风格、详细程度、是否显示思考过程、是否流式输出
     */
    private String buildPreferenceInstructions(AgentRequest request) {
        if (request.getUserPreferences() == null || request.getUserPreferences().isEmpty()) {
            return "";
        }

        Map<String, Object> prefs = request.getUserPreferences();
        StringBuilder sb = new StringBuilder("\n\n## 用户偏好设置（严格遵守）\n");

        // 1. 响应风格
        String responseStyle = prefs.getOrDefault("responseStyle", "").toString();
        if ("简洁".equals(responseStyle)) {
            sb.append("- 【响应风格】直接说重点，少铺垫，像发微信一样简短有力。\n");
        } else if ("专业".equals(responseStyle)) {
            sb.append("- 【响应风格】用专业视角分析，可以多一些战术层面的深度拆解，像教练复盘一样。\n");
        } else {
            // 详细（默认）
            sb.append("- 【响应风格】像带新手朋友一样，把来龙去脉讲清楚，新手听了也能懂。\n");
        }

        // 2. 详细程度 1-5
        Object levelObj = prefs.get("detailLevel");
        int level = 3; // 默认适中
        if (levelObj instanceof Integer i) level = i;
        else if (levelObj instanceof String s) {
            try { level = Integer.parseInt(s); } catch (NumberFormatException ignored) {}
        }

        String wordGuide = switch (level) {
            case 1 -> "一句话讲清楚就行，控制在 80-150 字，不废话";
            case 2 -> "简明扼要，150-300 字，抓核心要点";
            case 3 -> "正常聊天节奏，300-500 字，该说的都说到";
            case 4 -> "稍微展开讲讲，400-700 字，把逻辑和细节交代明白";
            case 5 -> "知无不言，500-1000 字，像写攻略一样详细展开";
            default -> "正常聊天节奏，300-500 字，该说的都说到";
        };
        sb.append("- 【详细程度】").append(wordGuide).append("。\n");

        // 3. 显示思考过程（showReasoning = false 时不输出推理步骤）
        Object showReasoning = prefs.get("showReasoning");
        boolean reasoning = !(showReasoning instanceof Boolean b) || b;
        if (!reasoning) {
            sb.append("- 【思考过程】不用解释你是怎么想的，直接扔结论就好。\n");
        } else {
            sb.append("- 【思考过程】可以顺便说说你的分析思路，让大家知道你为什么这么推荐。\n");
        }

        return sb.toString();
    }
}
