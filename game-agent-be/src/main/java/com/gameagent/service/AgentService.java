package com.gameagent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameagent.config.KafkaEventProducer;
import com.gameagent.dto.*;
import com.gameagent.entity.Conversation;
import com.gameagent.entity.Memory;
import com.gameagent.entity.Message;
import com.gameagent.agent.AgentExecutor;
import com.gameagent.agent.PlanningEngine;
import com.gameagent.agent.ToolSelector;
import com.gameagent.repository.ConversationRepository;
import com.gameagent.repository.MessageRepository;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Agent规划服务
 * 提供任务规划、执行、评估、工具调用等功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {
    
    private final RAGService ragService;
    private final MemoryService memoryService;
    private final ToolService toolService;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    
    private final AgentExecutor agentExecutor;
    private final PlanningEngine planningEngine;
    private final ToolSelector toolSelector;
    private final AnalyticsService analyticsService;
    
    /** LLM 对话模型（LangChain4j Bean） */
    private final ChatLanguageModel chatLanguageModel;
    
    @Qualifier("agentEventProducer")
    private final KafkaEventProducer agentEventProducer;
    
    @Qualifier("ragEventProducer")
    private final KafkaEventProducer ragEventProducer;
    
    private static final String AGENT_RESPONSE_KEY = "agent:response:";
    private static final int MAX_ITERATIONS = 10;
    
    /**
     * 处理Agent请求
     * @param request Agent请求
     * @return Agent响应
     */
    public AgentResponse processRequest(AgentRequest request) {
        log.info("处理Agent请求: conversationId={}, userInput={}", 
            request.getConversationId(), request.getUserInput());
        
        long startTime = System.currentTimeMillis();
        
        try {
            // 获取对话上下文
            List<Message> history = getConversationHistory(request.getConversationId());
            Long userId = extractUserId(request.getConversationId());
            
            // 检索相关记忆（增强上下文理解）
            String memoryContext = buildMemoryContext(userId, request.getConversationId(), request.getUserInput());
            if (memoryContext != null && !memoryContext.isEmpty()) {
                if (request.getContext() == null) {
                    request.setContext(new HashMap<>());
                }
                request.getContext().put("memoryContext", memoryContext);
            }
            
            // 1. 任务规划（使用 LLM 语义分类）
            List<PlanningEngine.TaskStep> plan = planningEngine.createPlan(
                request.getUserInput(), 
                history,
                request.getAvailableTools(),
                chatLanguageModel
            );
            
            log.info("任务规划完成: steps={}, intent={}", plan.size(),
                request.getContext() != null ? request.getContext().get("intent") : "unknown");
            
            // 2. 执行任务（传入 LLM 模型用于生成回答）
            AgentResponse response = agentExecutor.execute(plan, request, history, chatLanguageModel);
            
            // 3. 答案事实核查
            if (response.getContent() != null && !response.getContent().isEmpty()) {
                try {
                    Long gameId = parseGameId(request.getGameId());
                    String ragContext = response.getResults() != null ?
                        response.getResults().toString() : null;
                    Map<String, Object> factCheckResult = ragService.factCheck(
                        response.getContent(), ragContext, gameId);
                    if (factCheckResult != null) {
                        if (response.getResults() == null) {
                            response.setResults(new HashMap<>());
                        }
                        response.getResults().put("factCheck", factCheckResult);

                        // 验证率过低时追加免责声明
                        Object verified = factCheckResult.get("verified");
                        if (Boolean.FALSE.equals(verified)) {
                            response.setContent(response.getContent() +
                                "\n\n---\n> ⚠ 以上部分信息暂无法在知识库中完全验证，仅供参考。");
                        }
                    }
                } catch (Exception e) {
                    log.warn("事实核查失败，跳过: {}", e.getMessage());
                }
            }
            
            // 4. 格式化响应
            response = formatResponse(response);
            
            // 5. 添加到记忆
            memoryService.addToMemory(
                extractUserId(request.getConversationId()),
                request.getConversationId(),
                "user: " + request.getUserInput()
            );
            memoryService.addToMemory(
                extractUserId(request.getConversationId()),
                request.getConversationId(),
                "assistant: " + response.getContent()
            );
            
            response.setExecutionTime(System.currentTimeMillis() - startTime);
            response.setIsComplete(true);
            
            log.info("Agent请求处理完成: conversationId={}, time={}ms", 
                request.getConversationId(), response.getExecutionTime());
            
            // 发布Kafka事件
            publishAgentEvent(request.getConversationId(), plan.size(), response.getExecutionTime());

            // 异步记录分析数据到MongoDB
            try {
                analyticsService.recordRequest(
                        request.getConversationId(),
                        userId,
                        request.getContext() != null
                                ? (Long) request.getContext().get("gameId") : null,
                        "QUERY",
                        request.getUserInput(),
                        response.getContent() != null ? response.getContent().length() : 0,
                        response.getExecutionTime(),
                        response.getToolCalls() != null ? response.getToolCalls().size() : 0,
                        null,
                        response.getTotalTokens() != null ? response.getTotalTokens().intValue() : 0,
                        true,
                        null
                );
            } catch (Exception e) {
                log.warn("记录分析数据失败(非关键): {}", e.getMessage());
            }
            
            return response;
            
        } catch (Exception e) {
            log.error("Agent请求处理失败", e);
            return handleError(e, request);
        }
    }
    
    /**
     * 任务规划
     * @param userInput 用户输入
     * @param history 历史消息
     * @param availableTools 可用工具
     * @return 任务步骤列表
     */
    public List<PlanningEngine.TaskStep> plan(String userInput, List<Message> history, 
                                               List<String> availableTools) {
        log.info("任务规划: userInput={}", userInput);
        return planningEngine.createPlan(userInput, history, availableTools);
    }
    
    /**
     * 执行任务
     * @param steps 任务步骤
     * @param request 请求
     * @param history 历史
     * @return Agent响应
     */
    public AgentResponse execute(List<PlanningEngine.TaskStep> steps, AgentRequest request, 
                                  List<Message> history) {
        log.info("执行任务: steps={}", steps.size());
        return agentExecutor.execute(steps, request, history, chatLanguageModel);
    }
    
    /**
     * 评估结果
     * @param result 执行结果
     * @param expected 期望结果
     * @return 评估结果
     */
    public Map<String, Object> evaluate(Object result, Object expected) {
        log.info("评估结果");
        return planningEngine.evaluateResult(result, expected);
    }
    
    /**
     * 重新规划
     * @param originalPlan 原计划
     * @param feedback 反馈信息
     * @return 新计划
     */
    public List<PlanningEngine.TaskStep> replan(List<PlanningEngine.TaskStep> originalPlan, 
                                                 String feedback) {
        log.info("重新规划: feedback={}", feedback);
        return planningEngine.replan(originalPlan, feedback);
    }
    
    /**
     * 选择工具
     * @param task 任务描述
     * @param availableTools 可用工具列表
     * @return 选择的工具列表
     */
    public List<String> selectTools(String task, List<String> availableTools) {
        log.info("选择工具: task={}, availableCount={}", task, availableTools.size());
        return toolSelector.selectTools(task, availableTools);
    }
    
    /**
     * 调用工具
     * @param toolName 工具名称
     * @param params 参数
     * @return 工具执行结果
     */
    public Object invokeTool(String toolName, Map<String, Object> params) {
        log.info("调用工具: toolName={}", toolName);
        try {
            return toolService.executeTool(toolName, params);
        } catch (Exception e) {
            log.error("工具调用失败: toolName={}", toolName, e);
            return Map.of("error", e.getMessage());
        }
    }
    
    /**
     * 聚合结果
     * @param toolResults 工具执行结果列表
     * @param request 请求
     * @return 聚合后的结果
     */
    public Map<String, Object> aggregateResults(List<Object> toolResults, AgentRequest request) {
        log.info("聚合结果: count={}", toolResults.size());
        
        Map<String, Object> aggregated = new HashMap<>();
        aggregated.put("toolResults", toolResults);
        aggregated.put("count", toolResults.size());
        
        // 根据结果类型进行聚合
        List<String> texts = new ArrayList<>();
        List<Map<String, Object>> data = new ArrayList<>();
        
        for (Object result : toolResults) {
            if (result instanceof String) {
                texts.add((String) result);
            } else if (result instanceof Map) {
                data.add((Map<String, Object>) result);
            }
        }
        
        if (!texts.isEmpty()) {
            aggregated.put("textSummary", String.join("\n---\n", texts));
        }
        
        if (!data.isEmpty()) {
            aggregated.put("data", data);
        }
        
        return aggregated;
    }
    
    /**
     * 格式化响应
     * @param response 原始响应
     * @return 格式化后的响应
     */
    public AgentResponse formatResponse(AgentResponse response) {
        log.info("格式化响应");
        
        // 只移除首尾空白，保留 Markdown 格式（换行、缩进等）
        if (response.getContent() != null) {
            response.setContent(response.getContent().trim());
        }
        
        return response;
    }
    
    /**
     * 流式响应
     * 优先使用真实 LLM token 流式输出；LLM不可用时使用字符级打字机效果返回已有结果
     * @param request 请求
     * @param callback 回调函数
     */
    public void streamResponse(AgentRequest request, StreamCallback callback) {
        log.info("流式响应: conversationId={}", request.getConversationId());
        
        try {
            String responseId = UUID.randomUUID().toString();
            
            AgentResponse response = AgentResponse.builder()
                .responseId(responseId)
                .content("")
                .steps(new ArrayList<>())
                .toolCalls(new ArrayList<>())
                .results(new HashMap<>())
                .status("PROCESSING")
                .build();
            
            String key = AGENT_RESPONSE_KEY + responseId;
            redisTemplate.opsForValue().set(key, response, 30, TimeUnit.MINUTES);
            
            callback.onStart(responseId);
            
            // 异步生成并流式发送
            Thread.startVirtualThread(() -> {
                try {
                    AgentResponse result = processRequest(request);
                    result.setResponseId(responseId);
                    redisTemplate.opsForValue().set(key, result, 30, TimeUnit.MINUTES);
                    
                    // 流式输出内容（字符级打字机效果，兼容无LLM场景）
                    String content = result.getContent() != null ? result.getContent() : "抱歉，无法生成回复";
                    streamContentWithChunks(content, callback);
                    
                    callback.onComplete(result);
                    
                } catch (Exception e) {
                    log.error("流式响应生成失败", e);
                    callback.onError(e);
                }
            });
            
        } catch (Exception e) {
            log.error("流式响应初始化失败", e);
            callback.onError(e);
        }
    }
    
    /**
     * 将完整内容按字符/词组分块发送，实现打字机效果
     */
    private void streamContentWithChunks(String content, StreamCallback callback) {
        if (content == null || content.isEmpty()) return;
        
        int length = content.length();
        int index = 0;
        while (index < length) {
            // 每次发送 1-3 个字符，标点符号单独发送以获得更好的阅读节奏
            int step = 1;
            if (index + 1 < length && !isPunctuation(content.charAt(index))) {
                step = Math.min(3, length - index);
            }
            String chunk = content.substring(index, Math.min(index + step, length));
            callback.onChunk(chunk);
            index += step;
            
            // 控制流速：约 30-50 个字符/秒
            try {
                Thread.sleep(chunk.matches(".*[。！？\\n\\.!?].*") ? 120 : 30);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
    
    private boolean isPunctuation(char c) {
        return "。，；：！？\"'\"（）【】、.!?;:,'\"()[]".indexOf(c) >= 0;
    }
    
    /**
     * 错误处理
     * @param error 错误信息
     * @param request 请求
     * @return Agent响应
     */
    private AgentResponse handleError(Exception error, AgentRequest request) {
        log.error("Agent处理错误", error);
        
        AgentResponse response = AgentResponse.builder()
            .status("ERROR")
            .error(error.getMessage())
            .isComplete(false)
            .build();
        
        // 尝试降级处理
        try {
            // 获取相关上下文
            Conversation conversation = conversationRepository.findById(request.getConversationId())
                .orElse(null);
            
            if (conversation != null) {
                String context = ragService.getRelevantContext(
                    request.getUserInput(), 
                    conversation.getGameId(), 
                    2000
                );
                
                response.setContent("抱歉，处理您的请求时遇到了问题。但我可以为您提供相关信息：\n\n" + context);
                response.setStatus("DEGRADED");
            }
            
        } catch (Exception e) {
            log.error("降级处理失败", e);
            response.setContent("抱歉，系统暂时无法处理您的请求，请稍后重试。");
        }

        // 异步记录失败分析
        try {
            analyticsService.recordRequest(
                    request.getConversationId(),
                    null, null, "ERROR",
                    request.getUserInput(), 0,
                    0, 0, null, 0,
                    false, error.getMessage()
            );
        } catch (Exception ex) {
            log.warn("记录失败分析数据(非关键): {}", ex.getMessage());
        }
        
        return response;
    }
    
    /**
     * 判断是否应该停止
     * @param iteration 当前迭代次数
     * @param response 当前响应
     * @return 是否停止
     */
    public boolean shouldStop(int iteration, AgentResponse response) {
        // 达到最大迭代次数
        if (iteration >= MAX_ITERATIONS) {
            log.info("达到最大迭代次数，停止执行");
            return true;
        }
        
        // 已获得有效结果
        if (response.getContent() != null && !response.getContent().isEmpty() && response.getIsComplete()) {
            return true;
        }
        
        // 出现错误
        if (response.getError() != null) {
            return true;
        }
        
        return false;
    }
    
    /**
     * 摘要对话 - 使用 LLM 生成对话摘要
     * @param messages 消息列表
     * @return 摘要
     */
    public String summarizeConversation(List<Message> messages) {
        log.info("摘要对话: messageCount={}", messages.size());
        
        if (messages == null || messages.isEmpty()) {
            return "对话摘要生成失败";
        }
        
        try {
            // 构建对话文本
            StringBuilder conversationText = new StringBuilder();
            int maxMessages = Math.min(messages.size(), 20);
            for (int i = 0; i < maxMessages; i++) {
                Message msg = messages.get(i);
                String role = msg.getRole() == 1 ? "用户" : "AI助手";
                String content = msg.getContent() != null ? msg.getContent() : "";
                // 截断过长的单条消息
                if (content.length() > 300) {
                    content = content.substring(0, 300) + "...";
                }
                conversationText.append(role).append(": ").append(content).append("\n");
            }
            
            // 调用 LLM 生成摘要
            String prompt = "请用简洁的中文总结以下游戏问答对话的核心内容，重点概括用户的问题和AI的回答要点，"
                + "控制在100字以内：\n\n" + conversationText.toString();
            
            String summary = chatLanguageModel.generate(prompt);
            log.info("LLM摘要生成成功: summaryLength={}", summary != null ? summary.length() : 0);
            
            return summary != null ? summary : "对话摘要生成失败";
            
        } catch (Exception e) {
            log.error("摘要对话失败，使用降级方案", e);
            // 降级方案：取前100字符
            StringBuilder fallback = new StringBuilder();
            int count = Math.min(messages.size(), 3);
            for (int i = 0; i < count; i++) {
                String content = messages.get(i).getContent();
                if (content != null) {
                    fallback.append(content);
                }
            }
            String fb = fallback.toString();
            return fb.length() > 100 ? fb.substring(0, 100) + "..." : fb;
        }
    }
    
    /**
     * 获取对话历史
     */
    private List<Message> getConversationHistory(Long conversationId) {
        return messageRepository.findTop50ByConversationIdOrderByCreatedAtAsc(conversationId);
    }
    
    /**
     * 提取用户ID
     */
    private Long extractUserId(Long conversationId) {
        return conversationRepository.findById(conversationId)
            .map(Conversation::getUserId)
            .orElse(0L);
    }

    /**
     * 解析游戏ID（String → Long）
     */
    private Long parseGameId(String gameIdStr) {
        if (gameIdStr == null || gameIdStr.isEmpty()) return null;
        try {
            return Long.parseLong(gameIdStr);
        } catch (NumberFormatException e) {
            return null;
        }
    }
    
    /**
     * 构建记忆上下文
     * 检索与用户问题相关的长期记忆和当前对话历史
     */
    private String buildMemoryContext(Long userId, Long conversationId, String userInput) {
        try {
            StringBuilder memoryContext = new StringBuilder();
            
            // 1. 搜索相关长期记忆
            List<Memory> relevantMemories = memoryService.searchMemory(userId, userInput);
            if (relevantMemories != null && !relevantMemories.isEmpty()) {
                memoryContext.append("## 相关历史记忆\n");
                relevantMemories.stream()
                    .limit(5)
                    .forEach(m -> memoryContext.append("- ").append(m.getContent()).append("\n"));
            }
            
            // 2. 获取当前对话的短期记忆
            List<Memory> recentMemories = memoryService.getRecentHistory(userId, conversationId);
            if (recentMemories != null && !recentMemories.isEmpty()) {
                memoryContext.append("\n## 当前对话记忆\n");
                recentMemories.stream()
                    .limit(10)
                    .forEach(m -> memoryContext.append("- ").append(m.getContent()).append("\n"));
            }
            
            return memoryContext.toString();
        } catch (Exception e) {
            log.warn("构建记忆上下文失败(非关键): {}", e.getMessage());
            return "";
        }
    }
    
    /**
     * 发布Agent事件到Kafka
     */
    private void publishAgentEvent(Long conversationId, int stepCount, long executionTime) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("type", "AGENT_PROCESSED");
            event.put("conversationId", conversationId);
            event.put("stepCount", stepCount);
            event.put("executionTime", executionTime);
            event.put("timestamp", System.currentTimeMillis());
            agentEventProducer.sendEvent(String.valueOf(conversationId), event);
        } catch (Exception e) {
            log.warn("Kafka Agent事件发布失败(非关键): {}", e.getMessage());
        }
    }
    
    /**
     * 发布RAG事件到Kafka
     */
    private void publishRAGEvent(String query, int resultCount, long latencyMs) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("type", "RAG_SEARCHED");
            event.put("query", query != null ? query.substring(0, Math.min(100, query.length())) : "");
            event.put("resultCount", resultCount);
            event.put("latencyMs", latencyMs);
            event.put("timestamp", System.currentTimeMillis());
            ragEventProducer.sendEvent(query != null ? query.substring(0, Math.min(50, query.length())) : "unknown", event);
        } catch (Exception e) {
            log.warn("Kafka RAG事件发布失败(非关键): {}", e.getMessage());
        }
    }
    
    /**
     * 流式回调接口
     */
    public interface StreamCallback {
        void onStart(String responseId);
        void onChunk(String content);
        void onComplete(AgentResponse response);
        void onError(Exception error);
    }
}
