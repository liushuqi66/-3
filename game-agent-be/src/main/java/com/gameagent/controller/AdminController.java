package com.gameagent.controller;

import com.gameagent.entity.Game;
import com.gameagent.entity.KnowledgeDocument;
import com.gameagent.entity.User;
import com.gameagent.repository.GameRepository;
import com.gameagent.repository.KnowledgeDocumentRepository;
import com.gameagent.repository.UserRepository;
import com.gameagent.service.RAGService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员控制器 - 管理游戏智能体和知识库
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final GameRepository gameRepository;
    private final KnowledgeDocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final RAGService ragService;

    /**
     * 检查当前用户是否为管理员
     */
    private User getAdminUser(UserDetails userDetails) {
        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        if (user.getRole() != 3) {
            throw new RuntimeException("权限不足，仅管理员可操作");
        }
        return user;
    }

    // ==================== 游戏智能体管理 ====================

    /**
     * 获取所有游戏列表（含禁用）
     */
    @GetMapping("/games")
    public ResponseEntity<ApiResponse<List<Game>>> listGames(
            @AuthenticationPrincipal UserDetails userDetails) {
        getAdminUser(userDetails);
        List<Game> games = gameRepository.findAll().stream()
                .filter(g -> g.getDeleted() == 0)
                .toList();
        return ApiResponse.success(games, "获取成功");
    }

    /**
     * 根据ID获取游戏详情
     */
    @GetMapping("/game/{gameId}")
    public ResponseEntity<ApiResponse<Game>> getGame(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long gameId) {
        getAdminUser(userDetails);
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("游戏不存在"));
        return ApiResponse.success(game, "获取成功");
    }

    /**
     * 创建新游戏智能体
     */
    @PostMapping("/game")
    public ResponseEntity<ApiResponse<Game>> createGame(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody Map<String, Object> request) {
        User admin = getAdminUser(userDetails);
        log.info("管理员 {} 创建游戏: {}", admin.getUsername(), request.get("name"));

        String name = (String) request.get("name");
        if (name == null || name.isBlank()) {
            return ApiResponse.error("游戏名称不能为空");
        }

        // 检查重名
        if (gameRepository.findByName(name.trim()).isPresent()) {
            return ApiResponse.error("游戏 '" + name + "' 已存在");
        }

        Game game = Game.builder()
                .name(name.trim())
                .description(request.get("description") != null ? (String) request.get("description") : "")
                .category(request.get("category") != null ? (String) request.get("category") : "")
                .icon(request.get("icon") != null ? (String) request.get("icon") : "")
                .coverImage(request.get("coverImage") != null ? (String) request.get("coverImage") : "")
                .developer(request.get("developer") != null ? (String) request.get("developer") : "")
                .status(1)
                .sortOrder(request.get("sortOrder") != null ? ((Number) request.get("sortOrder")).intValue() : 0)
                .deleted(0)
                .build();

        Game saved = gameRepository.save(game);
        log.info("游戏创建成功: id={}, name={}", saved.getId(), saved.getName());
        return ApiResponse.success(saved, "游戏智能体创建成功");
    }

    /**
     * 更新游戏信息
     */
    @PutMapping("/game/{gameId}")
    public ResponseEntity<ApiResponse<Game>> updateGame(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long gameId,
            @RequestBody Map<String, Object> request) {
        User admin = getAdminUser(userDetails);
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("游戏不存在"));

        if (request.containsKey("name")) game.setName((String) request.get("name"));
        if (request.containsKey("description")) game.setDescription((String) request.get("description"));
        if (request.containsKey("category")) game.setCategory((String) request.get("category"));
        if (request.containsKey("icon")) game.setIcon((String) request.get("icon"));
        if (request.containsKey("coverImage")) game.setCoverImage((String) request.get("coverImage"));
        if (request.containsKey("developer")) game.setDeveloper((String) request.get("developer"));
        if (request.containsKey("status")) game.setStatus(((Number) request.get("status")).intValue());
        if (request.containsKey("sortOrder")) game.setSortOrder(((Number) request.get("sortOrder")).intValue());

        Game saved = gameRepository.save(game);
        log.info("管理员 {} 更新游戏: id={}, name={}", admin.getUsername(), saved.getId(), saved.getName());
        return ApiResponse.success(saved, "游戏信息更新成功");
    }

    /**
     * 删除游戏（逻辑删除）
     */
    @DeleteMapping("/game/{gameId}")
    public ResponseEntity<ApiResponse<Void>> deleteGame(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long gameId) {
        User admin = getAdminUser(userDetails);
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("游戏不存在"));
        game.setDeleted(1);
        gameRepository.save(game);
        log.info("管理员 {} 删除游戏: id={}, name={}", admin.getUsername(), gameId, game.getName());
        return ApiResponse.success(null, "游戏已删除");
    }

    /**
     * 启用/禁用游戏
     */
    @PutMapping("/game/{gameId}/status")
    public ResponseEntity<ApiResponse<Game>> toggleGameStatus(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long gameId,
            @RequestBody Map<String, Integer> request) {
        User admin = getAdminUser(userDetails);
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("游戏不存在"));
        game.setStatus(request.get("status"));
        Game saved = gameRepository.save(game);
        log.info("管理员 {} 切换游戏状态: id={}, status={}", admin.getUsername(), gameId, saved.getStatus());
        return ApiResponse.success(saved, "状态更新成功");
    }

    // ==================== 知识库管理 ====================

    /**
     * 获取某游戏的所有知识文档（管理端）
     */
    @GetMapping("/game/{gameId}/knowledge")
    public ResponseEntity<ApiResponse<List<KnowledgeDocument>>> listKnowledge(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long gameId) {
        getAdminUser(userDetails);
        List<KnowledgeDocument> allDocs = documentRepository.findAll().stream()
                .filter(d -> d.getGameId().equals(gameId) && d.getDeleted() == 0)
                .toList();
        return ApiResponse.success(allDocs, "获取成功");
    }

    /**
     * 为游戏添加知识文档
     */
    @PostMapping("/game/{gameId}/knowledge")
    public ResponseEntity<ApiResponse<KnowledgeDocument>> addKnowledge(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long gameId,
            @Valid @RequestBody Map<String, Object> request) {
        User admin = getAdminUser(userDetails);

        String title = (String) request.get("title");
        String content = (String) request.get("content");
        if (title == null || title.isBlank() || content == null || content.isBlank()) {
            return ApiResponse.error("标题和内容不能为空");
        }

        // 验证游戏存在
        gameRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("游戏不存在"));

        KnowledgeDocument doc = KnowledgeDocument.builder()
                .gameId(gameId)
                .title(title.trim())
                .content(content)
                .category(request.get("category") != null ? (String) request.get("category") : "攻略")
                .source(request.get("source") != null ? (String) request.get("source") : "管理员")
                .tags(request.get("tags") != null ? (String) request.get("tags") : "")
                .status(1)
                .reviewStatus(1)    // 管理员添加的文档自动审核通过
                .uploaderId(admin.getId())
                .uploaderName(admin.getUsername())
                .reviewedBy(admin.getId())
                .reviewedAt(LocalDateTime.now())
                .deleted(0)
                .build();

        KnowledgeDocument saved = documentRepository.save(doc);
        log.info("管理员 {} 为游戏 {} 添加知识文档: {}", admin.getUsername(), gameId, saved.getTitle());
        return ApiResponse.success(saved, "知识文档添加成功");
    }

    /**
     * 编辑知识文档
     */
    @PutMapping("/knowledge/{docId}")
    public ResponseEntity<ApiResponse<KnowledgeDocument>> updateKnowledge(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long docId,
            @RequestBody Map<String, Object> request) {
        User admin = getAdminUser(userDetails);
        KnowledgeDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new RuntimeException("文档不存在"));

        if (request.containsKey("title")) doc.setTitle((String) request.get("title"));
        if (request.containsKey("content")) doc.setContent((String) request.get("content"));
        if (request.containsKey("category")) doc.setCategory((String) request.get("category"));
        if (request.containsKey("tags")) doc.setTags((String) request.get("tags"));
        if (request.containsKey("source")) doc.setSource((String) request.get("source"));
        if (request.containsKey("status")) doc.setStatus(((Number) request.get("status")).intValue());

        KnowledgeDocument saved = documentRepository.save(doc);
        log.info("管理员 {} 更新知识文档: id={}", admin.getUsername(), docId);
        return ApiResponse.success(saved, "文档更新成功");
    }

    /**
     * 删除知识文档（逻辑删除）
     */
    @DeleteMapping("/knowledge/{docId}")
    public ResponseEntity<ApiResponse<Void>> deleteKnowledge(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long docId) {
        User admin = getAdminUser(userDetails);
        KnowledgeDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new RuntimeException("文档不存在"));
        doc.setDeleted(1);
        documentRepository.save(doc);
        log.info("管理员 {} 删除知识文档: id={}", admin.getUsername(), docId);
        return ApiResponse.success(null, "文档已删除");
    }

    // ==================== 文档审核 ====================

    /**
     * 获取待审核文档列表
     */
    @GetMapping("/knowledge/review")
    public ResponseEntity<ApiResponse<List<KnowledgeDocument>>> listPendingReview(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Long gameId) {
        getAdminUser(userDetails);

        List<KnowledgeDocument> pending;
        if (gameId != null) {
            pending = documentRepository.findByGameIdAndReviewStatus(gameId, 0);
        } else {
            pending = documentRepository.findByReviewStatus(0,
                    org.springframework.data.domain.Pageable.unpaged()).getContent();
        }
        return ApiResponse.success(pending, "获取成功");
    }

    /**
     * 审核通过文档（通过后自动触发RAG向量索引，纳入智能体记忆库）
     */
    @PostMapping("/knowledge/{docId}/approve")
    public ResponseEntity<ApiResponse<KnowledgeDocument>> approveDocument(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long docId) {
        User admin = getAdminUser(userDetails);
        KnowledgeDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new RuntimeException("文档不存在"));

        if (doc.getReviewStatus() == 1) {
            return ApiResponse.error("该文档已审核通过");
        }

        doc.setReviewStatus(1);
        doc.setReviewedBy(admin.getId());
        doc.setReviewedAt(LocalDateTime.now());
        documentRepository.save(doc);

        // 异步触发RAG向量索引，纳入智能体记忆库
        try {
            ragService.ingestDocument(doc);
            log.info("管理员 {} 审核通过文档: id={}, title={}，已触发RAG索引",
                admin.getUsername(), docId, doc.getTitle());
        } catch (Exception e) {
            log.error("文档审核通过但RAG索引失败: id={}, error={}", docId, e.getMessage());
        }

        return ApiResponse.success(doc, "审核通过，文档已纳入智能体记忆库");
    }

    /**
     * 驳回文档
     */
    @PostMapping("/knowledge/{docId}/reject")
    public ResponseEntity<ApiResponse<KnowledgeDocument>> rejectDocument(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long docId,
            @RequestBody Map<String, String> request) {
        User admin = getAdminUser(userDetails);
        KnowledgeDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new RuntimeException("文档不存在"));

        String comment = request.getOrDefault("comment", "").trim();
        if (comment.isEmpty()) {
            return ApiResponse.error("请填写驳回理由");
        }

        doc.setReviewStatus(2);
        doc.setReviewComment(comment);
        doc.setReviewedBy(admin.getId());
        doc.setReviewedAt(LocalDateTime.now());
        documentRepository.save(doc);

        log.info("管理员 {} 驳回文档: id={}, title={}, 理由={}",
            admin.getUsername(), docId, doc.getTitle(), comment);
        return ApiResponse.success(doc, "文档已驳回");
    }

    // ==================== 仪表盘统计 ====================

    /**
     * 管理员仪表盘统计
     */
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> dashboard(
            @AuthenticationPrincipal UserDetails userDetails) {
        User admin = getAdminUser(userDetails);
        long gameCount = gameRepository.countByStatusAndDeleted(1, 0);
        long knowledgeCount = documentRepository.count();
        long userCount = userRepository.count();
        long pendingReviewCount = documentRepository.countByReviewStatus(0);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("gameCount", gameCount);
        stats.put("knowledgeCount", knowledgeCount);
        stats.put("userCount", userCount);
        stats.put("pendingReviewCount", pendingReviewCount);
        return ApiResponse.success(stats, "获取成功");
    }
}
