package com.gameagent.controller;

import com.gameagent.entity.KnowledgeDocument;
import com.gameagent.entity.User;
import com.gameagent.repository.KnowledgeDocumentRepository;
import com.gameagent.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 知识库 Controller - 提供知识文档的浏览、搜索和用户上传功能
 */
@Slf4j
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeDocumentRepository documentRepository;
    private final UserRepository userRepository;

    // ==================== 预设标签配置 ====================

    /** 按游戏分类的预设标签 */
    private static final Map<String, List<String>> PRESET_TAGS = Map.of(
        "FPS", List.of("枪法", "地图", "投掷物", "枪械", "战术", "经济", "身法", "道具", "点位", "新手"),
        "大逃杀", List.of("跳伞", "物资", "载具", "枪械", "毒圈", "战术", "地图", "狙击", "近战", "新手"),
        "RPG", List.of("角色", "武器", "副本", "任务", "配队", "元素", "圣遗物", "探索", "材料", "新手"),
        "MOBA", List.of("英雄", "出装", "铭文", "对线", "打野", "团战", "意识", "走位", "连招", "新手")
    );

    /** 通用标签 */
    private static final List<String> COMMON_TAGS = List.of(
        "新手入门", "进阶技巧", "高级攻略", "版本更新", "评测", "对比", "心得"
    );

    /**
     * 获取当前用户对象
     */
    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
            .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    // ==================== 知识库浏览 ====================

    /**
     * 获取知识文档列表（仅已通过审核的文档）
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> listDocuments(
            @RequestParam(required = false, defaultValue = "1") Long gameId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<KnowledgeDocument> result;

        if (keyword != null && !keyword.isBlank()) {
            result = documentRepository.searchApprovedByKeyword(gameId, keyword.trim(), pageable);
        } else if (category != null && !category.isBlank()) {
            result = documentRepository.findApprovedByGameIdAndCategory(gameId, category.trim(), pageable);
        } else {
            result = documentRepository.findApprovedByGameId(gameId, pageable);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("content", result.getContent());
        response.put("page", result.getNumber());
        response.put("size", result.getSize());
        response.put("totalElements", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());
        return ApiResponse.success(response, "获取成功");
    }

    /**
     * 获取知识文档详情
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<KnowledgeDocument>> getDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long gameId) {

        if (gameId != null) {
            return documentRepository.findByIdAndGameId(id, gameId)
                    .filter(d -> d.getReviewStatus() == 1 && d.getDeleted() == 0)
                    .map(doc -> ApiResponse.success(doc, "获取成功"))
                    .orElse(ApiResponse.notFound("文档不存在"));
        }
        return documentRepository.findById(id)
                .filter(d -> d.getReviewStatus() == 1 && d.getDeleted() == 0)
                .map(doc -> ApiResponse.success(doc, "获取成功"))
                .orElse(ApiResponse.notFound("文档不存在"));
    }

    /**
     * 获取预设标签列表
     */
    @GetMapping("/tags")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getPresetTags(
            @RequestParam(required = false) String gameCategory) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("common", COMMON_TAGS);
        if (gameCategory != null && PRESET_TAGS.containsKey(gameCategory)) {
            result.put("gameTags", PRESET_TAGS.get(gameCategory));
        } else {
            result.put("gameTags", Collections.emptyList());
        }
        // 也返回所有类别的标签供全局使用
        result.put("allGameTags", PRESET_TAGS);
        return ApiResponse.success(result, "获取成功");
    }

    /**
     * 获取所有分类列表
     */
    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<String>>> getCategories() {
        List<String> categories = Arrays.asList("攻略", "技巧", "数据", "新闻");
        return ApiResponse.success(categories, "获取成功");
    }

    // ==================== 用户上传 ====================

    /**
     * 用户上传知识文档（提交后需管理员审核）
     */
    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<KnowledgeDocument>> uploadDocument(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Object> request) {
        User user = getCurrentUser(userDetails);

        String title = (String) request.get("title");
        String content = (String) request.get("content");

        if (title == null || title.isBlank() || content == null || content.isBlank()) {
            return ApiResponse.error("标题和内容不能为空");
        }

        Long gameId = request.get("gameId") != null
            ? ((Number) request.get("gameId")).longValue()
            : 1L;

        KnowledgeDocument doc = KnowledgeDocument.builder()
            .gameId(gameId)
            .title(title.trim())
            .content(content)
            .category(request.get("category") != null ? (String) request.get("category") : "攻略")
            .source(request.get("source") != null ? (String) request.get("source") : user.getNickname())
            .tags(request.get("tags") != null ? (String) request.get("tags") : "")
            .status(0)           // 待索引
            .reviewStatus(0)     // 待审核
            .uploaderId(user.getId())
            .uploaderName(user.getNickname() != null ? user.getNickname() : user.getUsername())
            .deleted(0)
            .build();

        KnowledgeDocument saved = documentRepository.save(doc);
        log.info("用户 {} 上传知识文档: title={}, gameId={}, id={}",
            user.getUsername(), saved.getTitle(), saved.getGameId(), saved.getId());
        return ApiResponse.success(saved, "文档已提交，等待管理员审核");
    }

    /**
     * 获取我的上传记录（含审核状态）
     */
    @GetMapping("/my-uploads")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMyUploads(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        User user = getCurrentUser(userDetails);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<KnowledgeDocument> result = documentRepository.findByUploaderId(user.getId(), pageable);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("content", result.getContent());
        response.put("page", result.getNumber());
        response.put("size", result.getSize());
        response.put("totalElements", result.getTotalElements());
        response.put("totalPages", result.getTotalPages());
        return ApiResponse.success(response, "获取成功");
    }
}
