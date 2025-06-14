package com.gameagent.controller;

import com.gameagent.dto.*;
import com.gameagent.service.ConversationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 对话控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/conversation")
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    @PostMapping
    public ResponseEntity<ApiResponse<ConversationDTO>> createConversation(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody CreateConversationRequest request) {
        log.info("创建对话请求: user={}, gameId={}", user.getUsername(), request.getGameId());
        try {
            Long userId = getUserIdFromDetails(user);
            ConversationDTO conversation = conversationService.createConversation(userId, request);
            return ApiResponse.success(conversation, "对话创建成功");
        } catch (Exception e) {
            log.error("创建对话失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/message")
    public ResponseEntity<ApiResponse<MessageResponse>> sendMessage(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody SendMessageRequest request) {
        log.info("发送消息请求: user={}, conversationId={}", user.getUsername(), request.getConversationId());
        try {
            Long userId = getUserIdFromDetails(user);
            MessageResponse response = conversationService.sendMessage(userId, request);
            return ApiResponse.success(response, "消息发送成功");
        } catch (Exception e) {
            log.error("发送消息失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{conversationId}")
    public ResponseEntity<ApiResponse<ConversationDTO>> getConversationDetail(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long conversationId) {
        log.info("获取对话详情: conversationId={}", conversationId);
        try {
            Long userId = getUserIdFromDetails(user);
            ConversationDTO conversation = conversationService.getConversationDetail(userId, conversationId);
            return ApiResponse.success(conversation, "获取成功");
        } catch (Exception e) {
            log.error("获取对话详情失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{conversationId}/history")
    public ResponseEntity<ApiResponse<List<MessageResponse>>> getHistory(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("获取历史请求: conversationId={}", conversationId);
        try {
            List<MessageResponse> history = conversationService.getConversationHistory(conversationId, page, size);
            return ApiResponse.success(history, "获取成功");
        } catch (Exception e) {
            log.error("获取历史失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{conversationId}/context")
    public ResponseEntity<ApiResponse<List<MessageResponse>>> getContext(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long conversationId) {
        log.info("获取上下文请求: conversationId={}", conversationId);
        try {
            List<MessageResponse> context = conversationService.getConversationContext(conversationId);
            return ApiResponse.success(context, "获取成功");
        } catch (Exception e) {
            log.error("获取上下文失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{conversationId}/history")
    public ResponseEntity<ApiResponse<Void>> clearHistory(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long conversationId) {
        log.info("清除历史请求: conversationId={}", conversationId);
        try {
            Long userId = getUserIdFromDetails(user);
            conversationService.clearConversation(conversationId, userId);
            return ApiResponse.success(null, "历史已清除");
        } catch (Exception e) {
            log.error("清除历史失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/{conversationId}/summarize")
    public ResponseEntity<ApiResponse<String>> summarizeHistory(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long conversationId) {
        log.info("摘要历史请求: conversationId={}", conversationId);
        try {
            String summary = conversationService.summarizeHistory(conversationId);
            return ApiResponse.success(summary, "摘要完成");
        } catch (Exception e) {
            log.error("摘要历史失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<ApiResponse<Void>> deleteConversation(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long conversationId) {
        log.info("删除对话请求: conversationId={}", conversationId);
        try {
            Long userId = getUserIdFromDetails(user);
            conversationService.deleteConversation(conversationId, userId);
            return ApiResponse.success(null, "对话已删除");
        } catch (Exception e) {
            log.error("删除对话失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ConversationDTO>>> listConversations(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(required = false) Long gameId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("列出对话请求: user={}", user.getUsername());
        try {
            Long userId = getUserIdFromDetails(user);
            Page<ConversationDTO> conversations = conversationService.listConversations(userId, gameId, page, size);
            return ApiResponse.success(conversations, "获取成功");
        } catch (Exception e) {
            log.error("列出对话失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    private Long getUserIdFromDetails(UserDetails user) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getDetails() instanceof Long userId) {
            return userId;
        }
        throw new RuntimeException("无法获取当前用户ID");
    }
}
