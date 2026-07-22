package com.gameagent.controller;

import com.gameagent.dto.UserDTO;
import com.gameagent.entity.UserPreference;
import com.gameagent.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 用户管理控制器
 * 提供用户资料、偏好设置、收藏游戏等功能
 */
@Slf4j
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 获取用户资料
     */
    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<UserDTO>> getProfile() {
        log.info("获取用户资料");
        try {
            Long userId = getCurrentUserId();
            UserDTO profile = userService.getUserProfile(userId);
            return ApiResponse.success(profile, "获取成功");
        } catch (Exception e) {
            log.error("获取用户资料失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新用户资料
     */
    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserDTO>> updateProfile(
            @RequestBody Map<String, Object> updates) {
        log.info("更新用户资料");
        try {
            Long userId = getCurrentUserId();
            UserDTO profile = userService.updateUserProfile(userId, updates);
            return ApiResponse.success(profile, "更新成功");
        } catch (Exception e) {
            log.error("更新用户资料失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取用户偏好设置
     */
    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<UserPreference>> getPreferences() {
        log.info("获取用户偏好");
        try {
            Long userId = getCurrentUserId();
            UserPreference preferences = userService.getUserPreferences(userId);
            return ApiResponse.success(preferences, "获取成功");
        } catch (Exception e) {
            log.error("获取用户偏好失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新用户偏好设置
     */
    @PutMapping("/preferences")
    public ResponseEntity<ApiResponse<UserPreference>> updatePreferences(
            @RequestBody UserPreference preferences) {
        log.info("更新用户偏好");
        try {
            Long userId = getCurrentUserId();
            UserPreference updated = userService.updateUserPreferences(userId, preferences);
            return ApiResponse.success(updated, "更新成功");
        } catch (Exception e) {
            log.error("更新用户偏好失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取收藏游戏列表
     */
    @GetMapping("/favorites")
    public ResponseEntity<ApiResponse<List<Long>>> getFavoriteGames() {
        log.info("获取收藏游戏");
        try {
            Long userId = getCurrentUserId();
            List<Long> favorites = userService.getFavoriteGames(userId);
            return ApiResponse.success(favorites, "获取成功");
        } catch (Exception e) {
            log.error("获取收藏游戏失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 添加收藏游戏
     */
    @PostMapping("/favorites")
    public ResponseEntity<ApiResponse<Boolean>> addFavoriteGame(
            @RequestBody Map<String, Long> body) {
        log.info("添加收藏游戏: gameId={}", body.get("gameId"));
        try {
            Long userId = getCurrentUserId();
            Long gameId = body.get("gameId");
            if (gameId == null) {
                return ApiResponse.error("gameId不能为空");
            }
            boolean result = userService.addFavoriteGame(userId, gameId);
            return ApiResponse.success(result, "添加成功");
        } catch (Exception e) {
            log.error("添加收藏游戏失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 移除收藏游戏
     */
    @DeleteMapping("/favorites/{gameId}")
    public ResponseEntity<ApiResponse<Boolean>> removeFavoriteGame(
            @PathVariable Long gameId) {
        log.info("移除收藏游戏: gameId={}", gameId);
        try {
            Long userId = getCurrentUserId();
            boolean result = userService.removeFavoriteGame(userId, gameId);
            return ApiResponse.success(result, "移除成功");
        } catch (Exception e) {
            log.error("移除收藏游戏失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取成就列表
     */
    @GetMapping("/achievements")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAchievements() {
        log.info("获取成就");
        try {
            Long userId = getCurrentUserId();
            List<Map<String, Object>> achievements = userService.getAchievements(userId);
            return ApiResponse.success(achievements, "获取成功");
        } catch (Exception e) {
            log.error("获取成就失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取游戏历史
     */
    @GetMapping("/game-history")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getGameHistory(
            @RequestParam(defaultValue = "10") int limit) {
        log.info("获取游戏历史");
        try {
            Long userId = getCurrentUserId();
            List<Map<String, Object>> history = userService.getGameHistory(userId, limit);
            return ApiResponse.success(history, "获取成功");
        } catch (Exception e) {
            log.error("获取游戏历史失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 更新密码
     */
    @PutMapping("/password")
    public ResponseEntity<ApiResponse<Boolean>> updatePassword(
            @RequestBody Map<String, String> body) {
        log.info("更新密码");
        try {
            Long userId = getCurrentUserId();
            String oldPassword = body.get("oldPassword");
            String newPassword = body.get("newPassword");
            if (oldPassword == null || newPassword == null) {
                return ApiResponse.error("旧密码和新密码不能为空");
            }
            boolean result = userService.updatePassword(userId, oldPassword, newPassword);
            return ApiResponse.success(result, "密码更新成功");
        } catch (Exception e) {
            log.error("更新密码失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 上传头像
     */
    @PostMapping("/avatar")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadAvatar(
            @RequestParam("file") MultipartFile file) {
        log.info("上传头像: size={}", file != null ? file.getSize() : 0);
        try {
            if (file == null || file.isEmpty()) {
                return ApiResponse.error("请选择头像文件");
            }
            // 校验文件类型
            String contentType = file.getContentType();
            if (contentType == null || (!contentType.equals("image/jpeg")
                    && !contentType.equals("image/png")
                    && !contentType.equals("image/gif")
                    && !contentType.equals("image/webp"))) {
                return ApiResponse.error("仅支持 JPG/PNG/GIF/WebP 格式");
            }
            // 限制大小 5MB
            if (file.getSize() > 5 * 1024 * 1024) {
                return ApiResponse.error("头像文件不能超过 5MB");
            }
            Long userId = getCurrentUserId();
            String avatarUrl = userService.updateAvatar(userId, file);
            Map<String, String> result = Map.of("avatar", avatarUrl);
            return ApiResponse.success(result, "头像上传成功");
        } catch (Exception e) {
            log.error("上传头像失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取当前用户ID
     */
    private Long getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getDetails() instanceof Long userId) {
            return userId;
        }
        throw new RuntimeException("无法获取当前用户ID");
    }
}
