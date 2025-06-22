package com.gameagent.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameagent.dto.AgentRequest;
import com.gameagent.dto.AgentResponse;
import com.gameagent.entity.Conversation;
import com.gameagent.entity.Message;
import com.gameagent.repository.ConversationRepository;
import com.gameagent.repository.MessageRepository;
import com.gameagent.service.AgentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Agent WebSocket处理器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentWebSocketHandler extends TextWebSocketHandler {
    
    private final AgentService agentService;
    private final ObjectMapper objectMapper;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("WebSocket连接建立: sessionId={}", session.getId());
        sessions.put(session.getId(), session);
    }
    
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        log.info("WebSocket消息: sessionId={}", session.getId());
        
        try {
            // 解析请求
            Map<String, Object> request = objectMapper.readValue(message.getPayload(), Map.class);
            String action = (String) request.get("action");
            
            switch (action) {
                case "chat" -> handleChat(session, request);
                case "stream" -> handleStream(session, request);
                case "ping" -> sendPong(session);
                default -> sendError(session, "未知操作: " + action);
            }
            
        } catch (Exception e) {
            log.error("处理WebSocket消息失败", e);
            sendError(session, e.getMessage());
        }
    }
    
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        log.info("WebSocket连接关闭: sessionId={}, status={}", session.getId(), status);
        sessions.remove(session.getId());
    }
    
    /**
     * 处理聊天请求
     */
    private void handleChat(WebSocketSession session, Map<String, Object> request) throws IOException {
        Long conversationId = Long.parseLong(request.get("conversationId").toString());
        String userInput = (String) request.get("message");

        // 加载对话、保存用户消息、构建带 gameId 的上下文
        ConversationMessageContext ctx = prepareConversationContext(conversationId, userInput);

        AgentRequest agentRequest = AgentRequest.builder()
            .userInput(userInput)
            .conversationId(conversationId)
            .stream(false)
            .context(ctx.getContext())
            .build();

        AgentResponse response = agentService.processRequest(agentRequest);

        // 保存 AI 响应
        saveAiMessage(conversationId, ctx.getUserId(), response);

        sendMessage(session, Map.of(
            "type", "response",
            "data", response
        ));
    }
    
    /**
     * 处理流式请求
     */
    private void handleStream(WebSocketSession session, Map<String, Object> request) throws IOException {
        Long conversationId = Long.parseLong(request.get("conversationId").toString());
        String userInput = (String) request.get("message");

        // 加载对话、保存用户消息、构建带 gameId 的上下文
        ConversationMessageContext ctx = prepareConversationContext(conversationId, userInput);

        AgentRequest agentRequest = AgentRequest.builder()
            .userInput(userInput)
            .conversationId(conversationId)
            .stream(true)
            .context(ctx.getContext())
            .build();
        
        agentService.streamResponse(agentRequest, new AgentService.StreamCallback() {
            @Override
            public void onStart(String responseId) {
                try {
                    sendMessage(session, Map.of(
                        "type", "start",
                        "responseId", responseId
                    ));
                } catch (IOException e) {
                    log.error("发送开始消息失败", e);
                }
            }
            
            @Override
            public void onChunk(String content) {
                try {
                    sendMessage(session, Map.of(
                        "type", "chunk",
                        "content", content
                    ));
                } catch (IOException e) {
                    log.error("发送流式分块失败", e);
                }
            }
            
            @Override
            public void onComplete(AgentResponse response) {
                try {
                    // 保存 AI 响应到数据库，确保刷新后历史消息不丢失
                    saveAiMessage(conversationId, ctx.getUserId(), response);
                    sendMessage(session, Map.of(
                        "type", "complete",
                        "data", response
                    ));
                } catch (IOException e) {
                    log.error("发送完成消息失败", e);
                }
            }
            
            @Override
            public void onError(Exception error) {
                try {
                    sendError(session, error.getMessage());
                } catch (IOException e) {
                    log.error("发送错误消息失败", e);
                }
            }
        });
    }

    
    /**
     * 发送Pong
     */
    private void sendPong(WebSocketSession session) throws IOException {
        sendMessage(session, Map.of("type", "pong"));
    }
    
    /**
     * 发送错误
     */
    private void sendError(WebSocketSession session, String error) throws IOException {
        sendMessage(session, Map.of(
            "type", "error",
            "message", error
        ));
    }
    
    /**
     * 发送 JSON 消息
     */
    private void sendMessage(WebSocketSession session, Object message) throws IOException {
        if (session.isOpen()) {
            String json = objectMapper.writeValueAsString(message);
            session.sendMessage(new TextMessage(json));
        }
    }

    /**
     * 加载对话、保存用户消息、构建带 gameId 的上下文
     */
    private ConversationMessageContext prepareConversationContext(Long conversationId, String userInput) {
        Conversation conversation = conversationRepository.findById(conversationId)
            .orElseThrow(() -> new RuntimeException("对话不存在"));

        Long userId = conversation.getUserId();

        // 保存用户消息
        Message userMessage = Message.builder()
            .conversationId(conversationId)
            .userId(userId)
            .role(1)
            .content(userInput)
            .status(1)
            .build();
        messageRepository.save(userMessage);

        // 更新对话统计
        conversation.setMessageCount(conversation.getMessageCount() + 1);
        conversation.setUpdatedAt(LocalDateTime.now());
        conversation.setLastMessageAt(LocalDateTime.now());
        conversationRepository.save(conversation);

        // 构建上下文，注入 gameId 确保 Agent 按当前游戏域回答
        Map<String, Object> context = new HashMap<>();
        context.put("gameId", conversation.getGameId());
        context.put("gameName", conversation.getGameName());
        context.put("userId", userId);
        context.put("history", messageRepository.findTop50ByConversationIdOrderByCreatedAtAsc(conversationId));

        return new ConversationMessageContext(userId, context);
    }

    /**
     * 保存 AI 响应消息
     */
    private void saveAiMessage(Long conversationId, Long userId, AgentResponse response) {
        try {
            Message aiMessage = Message.builder()
                .conversationId(conversationId)
                .userId(userId)
                .role(2)
                .content(response.getContent() != null ? response.getContent() : "抱歉，无法生成回复")
                .reasoning(response.getReasoning())
                .status(1)
                .build();
            messageRepository.save(aiMessage);

            // 再次更新对话统计
            Conversation conversation = conversationRepository.findById(conversationId).orElse(null);
            if (conversation != null) {
                conversation.setMessageCount(conversation.getMessageCount() + 1);
                conversation.setUpdatedAt(LocalDateTime.now());
                conversation.setLastMessageAt(LocalDateTime.now());
                conversationRepository.save(conversation);
            }
        } catch (Exception e) {
            log.error("保存AI消息失败", e);
        }
    }

    /**
     * 用于在 WebSocket 回调中传递 userId 和上下文的不可变记录
     */
    private record ConversationMessageContext(Long userId, Map<String, Object> context) {
        Long getUserId() { return userId; }
        Map<String, Object> getContext() { return context; }
    }
}
