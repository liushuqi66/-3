package com.gameagent.service;

import com.gameagent.config.KafkaEventProducer;
import com.gameagent.dto.*;
import com.gameagent.entity.Conversation;
import com.gameagent.entity.Message;
import com.gameagent.repository.ConversationRepository;
import com.gameagent.repository.MessageRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;

import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 对话管理服务
 * 提供多轮对话、上下文管理、历史记录等功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConversationService {
    
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final MemoryService memoryService;
    private final AgentService agentService;
    private final UserService userService;
    
    @Qualifier("conversationEventProducer")
    private final KafkaEventProducer conversationEventProducer;
    
    /**
     * 创建新对话会话
     * @param userId 用户ID
     * @param request 创建请求
     * @return 对话DTO
     */
    @Transactional(rollbackFor = Exception.class)
    public ConversationDTO createConversation(Long userId, CreateConversationRequest request) {
        log.info("创建新对话: userId={}, gameId={}", userId, request.getGameId());
        
        // 创建对话
        Conversation conversation = Conversation.builder()
            .userId(userId)
            .gameId(request.getGameId())
            .gameName(request.getGameName())
            .title(request.getTitle() != null ? request.getTitle() : "新对话")
            .messageCount(0)
            .status(1)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .lastMessageAt(LocalDateTime.now())
            .build();
        
        conversation = conversationRepository.save(conversation);
        
        // 如果有初始消息，则发送
        if (request.getInitialMessage() != null && !request.getInitialMessage().isEmpty()) {
            Message message = Message.builder()
                .conversationId(conversation.getId())
                .userId(userId)
                .role(1)  // 用户消息
                .content(request.getInitialMessage())
                .status(1)
                .build();
            messageRepository.save(message);
            
            conversation.setMessageCount(1);
            conversationRepository.save(conversation);
        }
        
        log.info("对话创建成功: conversationId={}", conversation.getId());
        
        // 发布Kafka事件
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("type", "CONVERSATION_CREATED");
            event.put("conversationId", conversation.getId());
            event.put("userId", userId);
            event.put("gameId", request.getGameId());
            event.put("timestamp", System.currentTimeMillis());
            conversationEventProducer.sendEvent(String.valueOf(conversation.getId()), event);
        } catch (Exception e) {
            log.warn("Kafka事件发布失败(非关键): {}", e.getMessage());
        }
        
        return toDTO(conversation);
    }
    
    /**
     * 发送用户消息并获取AI响应
     * @param userId 用户ID
     * @param request 发送消息请求
     * @return 消息响应
     */
    @Transactional(rollbackFor = Exception.class)
    public MessageResponse sendMessage(Long userId, SendMessageRequest request) {
        log.info("发送消息: userId={}, conversationId={}", userId, request.getConversationId());
        
        // 验证对话存在
        Conversation conversation = conversationRepository.findById(request.getConversationId())
            .orElseThrow(() -> new RuntimeException("对话不存在"));
        
        // 记录 gameId 用于排查"选王者跳到CS2"等串游戏bug
        log.info("当前会话 gameId={}, gameName={}", conversation.getGameId(), conversation.getGameName());
        
        // 验证用户权限
        if (!conversation.getUserId().equals(userId)) {
            throw new RuntimeException("无权限访问此对话");
        }
        
        // 保存用户消息
        Message userMessage = Message.builder()
            .conversationId(request.getConversationId())
            .userId(userId)
            .role(1)
            .content(request.getContent())
            .status(1)
            .build();
        userMessage = messageRepository.save(userMessage);
        
        // 更新对话统计
        conversation.setMessageCount(conversation.getMessageCount() + 1);
        conversation.setUpdatedAt(LocalDateTime.now());
        conversation.setLastMessageAt(LocalDateTime.now());
        conversationRepository.save(conversation);
        
        // 获取对话上下文
        List<Message> history = getConversationHistoryMessages(request.getConversationId());
        
        // 获取用户偏好设置
        Map<String, Object> userPreferences = new HashMap<>();
        try {
            com.gameagent.entity.UserPreference pref = userService.getUserPreferences(userId);
            if (pref != null) {
                if (pref.getResponseStyle() != null) {
                    userPreferences.put("responseStyle", pref.getResponseStyle());
                }
                if (pref.getDetailLevel() != null) {
                    userPreferences.put("detailLevel", pref.getDetailLevel());
                }
                if (pref.getCustomSettings() != null) {
                    userPreferences.put("showReasoning", pref.getCustomSettings().getOrDefault("showReasoning", true));
                    userPreferences.put("streamOutput", pref.getCustomSettings().getOrDefault("streamOutput", true));
                }
            }
        } catch (Exception e) {
            log.warn("获取用户偏好失败，使用默认值: {}", e.getMessage());
        }

        // 调用Agent处理
        AgentRequest agentRequest = AgentRequest.builder()
            .userInput(request.getContent())
            .conversationId(request.getConversationId())
            .context(buildContext(history, conversation.getGameId()))
            .stream(request.getStream() != null ? request.getStream() : false)
            .userPreferences(userPreferences)
            .build();
        
        // 获取AI响应
        MessageResponse aiResponse = getAgentResponse(conversation, agentRequest);
        
        // 保存AI响应
        Message aiMessage = Message.builder()
            .conversationId(request.getConversationId())
            .userId(userId)
            .role(2)  // AI消息
            .content(aiResponse.getContent())
            .reasoning(aiResponse.getReasoning())
            .toolCalls(aiResponse.getToolCalls())
            .tokenCount(aiResponse.getTokenCount())
            .status(1)
            .build();
        messageRepository.save(aiMessage);
        
        // 更新对话统计
        conversation.setMessageCount(conversation.getMessageCount() + 1);
        conversationRepository.save(conversation);
        
        // 添加到记忆
        memoryService.addToMemory(userId, request.getConversationId(), request.getContent());
        memoryService.addToMemory(userId, request.getConversationId(), aiResponse.getContent());
        
        log.info("消息发送成功: messageId={}", userMessage.getId());
        
        // 发布Kafka事件
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("type", "MESSAGE_SENT");
            event.put("conversationId", request.getConversationId());
            event.put("userId", userId);
            event.put("content", request.getContent().substring(0, Math.min(100, request.getContent().length())));
            event.put("responseLength", aiResponse.getContent() != null ? aiResponse.getContent().length() : 0);
            event.put("stream", request.getStream() != null && request.getStream());
            event.put("timestamp", System.currentTimeMillis());
            conversationEventProducer.sendEvent(String.valueOf(request.getConversationId()), event);
        } catch (Exception e) {
            log.warn("Kafka事件发布失败(非关键): {}", e.getMessage());
        }
        
        return aiResponse;
    }
    
    /**
     * 获取对话历史记录
     * @param conversationId 对话ID
     * @param page 页码
     * @param size 每页大小
     * @return 消息列表
     */
    public List<MessageResponse> getConversationHistory(Long conversationId, int page, int size) {
        log.info("获取对话历史: conversationId={}, page={}, size={}", conversationId, page, size);
        
        Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        Page<Message> messagePage = messageRepository.findByConversationIdOrderByCreatedAtDesc(
            conversationId, pageable);
        
        return messagePage.getContent().stream()
            .map(this::toMessageResponse)
            .collect(Collectors.toList());
    }
    
    /**
     * 获取带记忆的对话上下文
     * @param conversationId 对话ID
     * @return 上下文信息
     */
    public List<MessageResponse> getConversationContext(Long conversationId) {
        log.info("获取对话上下文: conversationId={}", conversationId);
        
        // 获取最近的消息
        List<Message> recentMessages = getConversationHistoryMessages(conversationId);
        
        // 获取记忆中的相关信息
        Conversation conversation = conversationRepository.findById(conversationId)
            .orElseThrow(() -> new RuntimeException("对话不存在"));
        
        List<com.gameagent.entity.Memory> memories = memoryService.getRecentHistory(
            conversation.getUserId(), conversationId);
        
        // 构建上下文
        List<MessageResponse> context = new ArrayList<>();
        context.addAll(recentMessages.stream()
            .map(this::toMessageResponse)
            .collect(Collectors.toList()));
        
        // 添加记忆信息
        memories.forEach(memory -> {
            MessageResponse memoryMessage = MessageResponse.builder()
                .content("[记忆] " + memory.getSummary())
                .role(3)  // System消息
                .createdAt(memory.getCreatedAt())
                .build();
            context.add(memoryMessage);
        });
        
        return context;
    }
    
    /**
     * 清除对话历史
     * @param conversationId 对话ID
     * @param userId 用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void clearConversation(Long conversationId, Long userId) {
        log.info("清除对话历史: conversationId={}, userId={}", conversationId, userId);
        
        // 验证权限
        Conversation conversation = conversationRepository.findById(conversationId)
            .orElseThrow(() -> new RuntimeException("对话不存在"));
        
        if (!conversation.getUserId().equals(userId)) {
            throw new RuntimeException("无权限操作此对话");
        }
        
        // 清除消息
        messageRepository.deleteByConversationId(conversationId);
        
        // 更新对话统计
        conversation.setMessageCount(0);
        conversationRepository.save(conversation);
        
        log.info("对话历史已清除: conversationId={}", conversationId);
    }
    
    /**
     * 对话历史摘要压缩
     * @param conversationId 对话ID
     * @return 摘要结果
     */
    @Transactional(rollbackFor = Exception.class)
    public String summarizeHistory(Long conversationId) {
        log.info("对话历史摘要压缩: conversationId={}", conversationId);
        
        // 获取对话
        Conversation conversation = conversationRepository.findById(conversationId)
            .orElseThrow(() -> new RuntimeException("对话不存在"));
        
        // 获取历史消息
        List<Message> history = getConversationHistoryMessages(conversationId);
        
        // 调用AI生成摘要
        String summary = agentService.summarizeConversation(history);
        
        // 更新对话摘要
        conversation.setSummary(summary);
        conversationRepository.save(conversation);
        
        // 清除旧消息，保留最近的几条
        if (history.size() > 10) {
            List<Message> toKeep = history.subList(0, 5);
            messageRepository.deleteAll(history.subList(5, history.size()));
        }
        
        log.info("对话历史摘要完成: conversationId={}, summary={}", conversationId, summary);
        
        return summary;
    }
    
    /**
     * 删除对话
     * @param conversationId 对话ID
     * @param userId 用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteConversation(Long conversationId, Long userId) {
        log.info("删除对话: conversationId={}, userId={}", conversationId, userId);
        
        // 验证权限
        Conversation conversation = conversationRepository.findById(conversationId)
            .orElseThrow(() -> new RuntimeException("对话不存在"));
        
        if (!conversation.getUserId().equals(userId)) {
            throw new RuntimeException("无权限操作此对话");
        }
        
        // 逻辑删除对话
        conversation.setDeleted(1);
        conversation.setStatus(0);
        conversationRepository.save(conversation);
        
        // 删除相关消息
        messageRepository.deleteByConversationId(conversationId);
        
        // 清除相关记忆
        memoryService.clearAllMemory(userId, conversationId);
        
        log.info("对话删除成功: conversationId={}", conversationId);
    }
    
    /**
     * 列出用户对话
     * @param userId 用户ID
     * @param gameId 游戏ID（可选）
     * @param page 页码
     * @param size 每页大小
     * @return 对话分页列表
     */
    public Page<ConversationDTO> listConversations(Long userId, Long gameId, int page, int size) {
        log.info("列出用户对话: userId={}, gameId={}, page={}, size={}", userId, gameId, page, size);
        
        Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        Page<Conversation> conversations;
        
        // 只查询活跃对话（status=1，排除已删除的）
        if (gameId != null) {
            conversations = conversationRepository.findByUserIdAndGameIdAndStatus(userId, gameId, 1, pageable);
        } else {
            conversations = conversationRepository.findActiveByUserId(userId, pageable);
        }
        
        return conversations.map(this::toDTO);
    }
    
    /**
     * 获取单个对话详情
     * @param userId 用户ID
     * @param conversationId 对话ID
     * @return 对话DTO
     */
    public ConversationDTO getConversationDetail(Long userId, Long conversationId) {
        log.info("获取对话详情: userId={}, conversationId={}", userId, conversationId);
        
        Conversation conversation = conversationRepository.findById(conversationId)
            .orElseThrow(() -> new RuntimeException("对话不存在"));
        
        if (!conversation.getUserId().equals(userId)) {
            throw new RuntimeException("无权限访问此对话");
        }
        
        return toDTO(conversation);
    }

    
    /**
     * 获取对话历史消息列表
     */
    private List<Message> getConversationHistoryMessages(Long conversationId) {
        return messageRepository.findTop50ByConversationIdOrderByCreatedAtAsc(conversationId);
    }
    
    /**
     * 构建上下文
     */
    private Map<String, Object> buildContext(List<Message> history, Long gameId) {
        Map<String, Object> context = new java.util.HashMap<>();
        context.put("history", history);
        context.put("timestamp", LocalDateTime.now());
        context.put("gameId", gameId);
        return context;
    }
    
    /**
     * 获取Agent响应
     * stream=true时，REST接口仍返回同步结果；真正的流式响应需通过WebSocket (/ws/agent, action=stream)
     */
    private MessageResponse getAgentResponse(Conversation conversation, AgentRequest request) {
        boolean isStream = request.getStream() != null && request.getStream();
        if (isStream) {
            log.info("流式请求通过REST接口（将返回完整结果），建议使用WebSocket端点获取实时流式响应");
        }
        
        // 统一使用同步处理（REST端点无法SSE流式返回）
        AgentResponse response = agentService.processRequest(request);
        
        return MessageResponse.builder()
            .role(2)
            .roleName("AI助手")
            .content(response.getContent())
            .reasoning(response.getReasoning())
            .toolCalls(convertToolCallsToString(response.getToolCalls()))
            .tokenCount(response.getTotalTokens() != null ? response.getTotalTokens().intValue() : 0)
            .status(1)
            .createdAt(LocalDateTime.now())
            .metadata(response.getResults())
            .build();
    }
    
    /**
     * 转换工具调用为字符串
     */
    private String convertToolCallsToString(List<AgentResponse.ToolCall> toolCalls) {
        if (toolCalls == null || toolCalls.isEmpty()) {
            return null;
        }
        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.writeValueAsString(toolCalls);
        } catch (Exception e) {
            log.error("转换工具调用失败", e);
            return null;
        }
    }
    
    /**
     * 转换为DTO
     */
    private ConversationDTO toDTO(Conversation conversation) {
        return ConversationDTO.builder()
            .id(conversation.getId())
            .userId(conversation.getUserId())
            .gameId(conversation.getGameId())
            .gameName(conversation.getGameName())
            .title(conversation.getTitle())
            .summary(conversation.getSummary())
            .messageCount(conversation.getMessageCount())
            .status(conversation.getStatus())
            .createdAt(conversation.getCreatedAt())
            .updatedAt(conversation.getUpdatedAt())
            .lastMessageAt(conversation.getLastMessageAt())
            .build();
    }
    
    /**
     * 转换为消息响应
     */
    private MessageResponse toMessageResponse(Message message) {
        return MessageResponse.builder()
            .id(message.getId())
            .conversationId(message.getConversationId())
            .role(message.getRole())
            .roleName(message.getRole() == 1 ? "用户" : (message.getRole() == 2 ? "AI助手" : "系统"))
            .content(message.getContent())
            .reasoning(message.getReasoning())
            .toolCalls(message.getToolCalls())
            .tokenCount(message.getTokenCount())
            .status(message.getStatus())
            .createdAt(message.getCreatedAt())
            .build();
    }
}
