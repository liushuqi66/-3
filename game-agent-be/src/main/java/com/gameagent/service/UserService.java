package com.gameagent.service;

import com.gameagent.dto.UserDTO;
import com.gameagent.entity.User;
import com.gameagent.entity.UserPreference;
import com.gameagent.repository.UserRepository;
import com.gameagent.repository.UserPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 用户管理服务
 * 提供用户信息管理、偏好设置等功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {
    
    private final UserRepository userRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;
    private final RedisTemplate<String, Object> redisTemplate;
    
    private static final String USER_CACHE_PREFIX = "user:profile:";
    private static final String UPLOAD_BASE_DIR = System.getProperty("user.dir") + "/uploads";
    
    /**
     * 获取用户资料
     * @param userId 用户ID
     * @return 用户DTO
     */
    public UserDTO getUserProfile(Long userId) {
        log.info("获取用户资料: userId={}", userId);
        
        // 先从缓存获取
        String cacheKey = USER_CACHE_PREFIX + userId;
        UserDTO cached = (UserDTO) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        UserDTO dto = toUserDTO(user);
        
        // 缓存
        redisTemplate.opsForValue().set(cacheKey, dto, 30, TimeUnit.MINUTES);
        
        return dto;
    }
    
    /**
     * 更新用户资料
     * @param userId 用户ID
     * @param updates 更新内容
     * @return 用户DTO
     */
    @Transactional(rollbackFor = Exception.class)
    public UserDTO updateUserProfile(Long userId, Map<String, Object> updates) {
        log.info("更新用户资料: userId={}", userId);
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        // 更新字段（null 安全：前端可能传入 null 值）
        if (updates.containsKey("nickname") && updates.get("nickname") != null) {
            user.setNickname(updates.get("nickname").toString());
        }
        if (updates.containsKey("bio") && updates.get("bio") != null) {
            user.setBio(updates.get("bio").toString());
        }
        if (updates.containsKey("phone") && updates.get("phone") != null) {
            user.setPhone(updates.get("phone").toString());
        }
        
        user = userRepository.save(user);
        
        // 清除缓存
        redisTemplate.delete(USER_CACHE_PREFIX + userId);
        
        log.info("用户资料更新成功: userId={}", userId);
        return toUserDTO(user);
    }
    
    /**
     * 获取用户偏好
     * @param userId 用户ID
     * @return 用户偏好
     */
    public UserPreference getUserPreferences(Long userId) {
        log.info("获取用户偏好: userId={}", userId);
        
        return preferenceRepository.findByUserId(userId)
            .orElseGet(() -> createDefaultPreference(userId));
    }
    
    /**
     * 更新用户偏好
     * @param userId 用户ID
     * @param preferences 偏好设置
     * @return 用户偏好
     */
    @Transactional(rollbackFor = Exception.class)
    public UserPreference updateUserPreferences(Long userId, UserPreference preferences) {
        log.info("更新用户偏好: userId={}", userId);
        
        UserPreference existing = preferenceRepository.findByUserId(userId)
            .orElseGet(() -> createDefaultPreference(userId));
        
        // 更新简单字段（null 安全：仅当有值时才更新）
        if (preferences.getFavoriteGames() != null) {
            existing.setFavoriteGames(preferences.getFavoriteGames());
        }
        if (preferences.getFavoriteGenres() != null) {
            existing.setFavoriteGenres(preferences.getFavoriteGenres());
        }
        if (preferences.getPreferredLanguage() != null) {
            existing.setPreferredLanguage(preferences.getPreferredLanguage());
        }
        if (preferences.getResponseStyle() != null) {
            existing.setResponseStyle(preferences.getResponseStyle());
        }
        if (preferences.getDetailLevel() != null) {
            existing.setDetailLevel(preferences.getDetailLevel());
        }

        // 增量合并 notificationSettings：保留已有 key，仅覆盖传入的 key
        if (preferences.getNotificationSettings() != null) {
            Map<String, Boolean> merged = new HashMap<>();
            if (existing.getNotificationSettings() != null) {
                merged.putAll(existing.getNotificationSettings());
            }
            merged.putAll(preferences.getNotificationSettings());
            existing.setNotificationSettings(merged);
        }

        // 增量合并 customSettings：保留已有 key，仅覆盖传入的 key
        if (preferences.getCustomSettings() != null) {
            Map<String, Object> merged = new HashMap<>();
            if (existing.getCustomSettings() != null) {
                merged.putAll(existing.getCustomSettings());
            }
            merged.putAll(preferences.getCustomSettings());
            existing.setCustomSettings(merged);
        }
        
        existing = preferenceRepository.save(existing);
        
        log.info("用户偏好更新成功: userId={}", userId);
        return existing;
    }
    
    /**
     * 获取收藏游戏
     * @param userId 用户ID
     * @return 游戏ID列表
     */
    public List<Long> getFavoriteGames(Long userId) {
        log.info("获取收藏游戏: userId={}", userId);
        
        UserPreference pref = getUserPreferences(userId);
        return pref.getFavoriteGames() != null ? pref.getFavoriteGames() : Collections.emptyList();
    }
    
    /**
     * 添加收藏游戏
     * @param userId 用户ID
     * @param gameId 游戏ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addFavoriteGame(Long userId, Long gameId) {
        log.info("添加收藏游戏: userId={}, gameId={}", userId, gameId);
        
        UserPreference pref = getUserPreferences(userId);
        
        List<Long> favorites = pref.getFavoriteGames();
        if (favorites == null) {
            favorites = new ArrayList<>();
        }
        
        if (!favorites.contains(gameId)) {
            favorites.add(gameId);
            pref.setFavoriteGames(favorites);
            preferenceRepository.save(pref);
        }
        
        return true;
    }
    
    /**
     * 移除收藏游戏
     * @param userId 用户ID
     * @param gameId 游戏ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFavoriteGame(Long userId, Long gameId) {
        log.info("移除收藏游戏: userId={}, gameId={}", userId, gameId);
        
        UserPreference pref = getUserPreferences(userId);
        
        List<Long> favorites = pref.getFavoriteGames();
        if (favorites != null) {
            favorites.remove(gameId);
            pref.setFavoriteGames(favorites);
            preferenceRepository.save(pref);
        }
        
        return true;
    }
    
    /**
     * 获取游戏历史
     * @param userId 用户ID
     * @param limit 数量限制
     * @return 游戏历史
     */
    public List<Map<String, Object>> getGameHistory(Long userId, int limit) {
        log.info("获取游戏历史: userId={}, limit={}", userId, limit);
        
        // 从Redis获取
        String key = "user:game_history:" + userId;
        List<Object> history = redisTemplate.opsForList().range(key, 0, limit - 1);
        
        if (history == null || history.isEmpty()) {
            return Collections.emptyList();
        }
        
        return history.stream()
            .filter(item -> item instanceof Map)
            .map(item -> (Map<String, Object>) item)
            .collect(Collectors.toList());
    }
    
    /**
     * 添加游戏历史
     * @param userId 用户ID
     * @param gameId 游戏ID
     * @param action 操作类型
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addGameHistory(Long userId, Long gameId, String action) {
        log.info("添加游戏历史: userId={}, gameId={}, action={}", userId, gameId, action);
        
        String key = "user:game_history:" + userId;
        
        Map<String, Object> entry = new HashMap<>();
        entry.put("gameId", gameId);
        entry.put("action", action);
        entry.put("timestamp", System.currentTimeMillis());
        
        // 添加到列表开头
        redisTemplate.opsForList().leftPush(key, entry);
        
        // 限制列表长度
        redisTemplate.opsForList().trim(key, 0, 99);
        
        // 设置过期时间
        redisTemplate.expire(key, 30, TimeUnit.DAYS);
        
        return true;
    }
    
    /**
     * 获取成就
     * @param userId 用户ID
     * @return 成就列表
     */
    public List<Map<String, Object>> getAchievements(Long userId) {
        log.info("获取成就: userId={}", userId);
        
        // 从Redis缓存获取
        String key = "user:achievements:" + userId;
        Object cached = redisTemplate.opsForValue().get(key);
        
        if (cached != null && cached instanceof List) {
            return (List<Map<String, Object>>) cached;
        }
        
        // 实际场景中应从数据库或外部服务获取
        List<Map<String, Object>> achievements = new ArrayList<>();
        
        // 示例成就
        Map<String, Object> achievement1 = new HashMap<>();
        achievement1.put("id", 1);
        achievement1.put("name", "初次见面");
        achievement1.put("description", "完成首次对话");
        achievement1.put("unlocked", true);
        achievement1.put("unlockedAt", "2024-01-01");
        achievements.add(achievement1);
        
        // 缓存
        redisTemplate.opsForValue().set(key, achievements, 1, TimeUnit.HOURS);
        
        return achievements;
    }
    
    /**
     * 更新头像
     * @param userId 用户ID
     * @param file 头像文件
     * @return 头像URL
     */
    @Transactional(rollbackFor = Exception.class)
    public String updateAvatar(Long userId, MultipartFile file) {
        log.info("更新头像: userId={}", userId);
        
        try {
            // 获取原始文件扩展名
            String originalFilename = file.getOriginalFilename();
            String extension = ".jpg";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            
            String filename = System.currentTimeMillis() + extension;
            String relativePath = "/uploads/avatars/" + userId + "/" + filename;
            
            // 保存文件到本地磁盘（使用绝对路径）
            java.nio.file.Path uploadDir = java.nio.file.Paths.get(UPLOAD_BASE_DIR, "avatars", String.valueOf(userId));
            if (!java.nio.file.Files.exists(uploadDir)) {
                java.nio.file.Files.createDirectories(uploadDir);
            }
            java.nio.file.Path targetPath = uploadDir.resolve(filename);
            file.transferTo(targetPath.toFile());
            
            // 删除旧头像文件
            User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
            if (user.getAvatar() != null && user.getAvatar().startsWith("/uploads/")) {
                try {
                    java.nio.file.Path oldFile = java.nio.file.Paths.get(UPLOAD_BASE_DIR, user.getAvatar().substring("/uploads/".length()));
                    java.nio.file.Files.deleteIfExists(oldFile);
                } catch (Exception ignored) {
                    log.warn("删除旧头像失败: {}", ignored.getMessage());
                }
            }
            
            user.setAvatar(relativePath);
            userRepository.save(user);
            
            // 清除缓存
            redisTemplate.delete(USER_CACHE_PREFIX + userId);
            
            log.info("头像更新成功: userId={}, url={}", userId, relativePath);
            return relativePath;
            
        } catch (Exception e) {
            log.error("更新头像失败", e);
            throw new RuntimeException("头像更新失败: " + e.getMessage());
        }
    }
    
    /**
     * 更新密码
     * @param userId 用户ID
     * @param oldPassword 旧密码
     * @param newPassword 新密码
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePassword(Long userId, String oldPassword, String newPassword) {
        log.info("更新密码: userId={}", userId);
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        // 验证旧密码
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("原密码错误");
        }
        
        // 更新密码
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        
        // 撤销所有令牌
        authService.revokeAllTokens(userId);
        
        log.info("密码更新成功: userId={}", userId);
        return true;
    }
    
    /**
     * 注销账户
     * @param userId 用户ID
     * @param password 密码确认
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deactivateAccount(Long userId, String password) {
        log.info("注销账户: userId={}", userId);
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        // 验证密码
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("密码错误");
        }
        
        // 禁用账户
        user.setStatus(0);
        userRepository.save(user);
        
        // 清除缓存
        redisTemplate.delete(USER_CACHE_PREFIX + userId);
        
        // 撤销令牌
        authService.revokeAllTokens(userId);
        
        log.info("账户已注销: userId={}", userId);
        return true;
    }
    
    /**
     * 创建默认偏好
     */
    private UserPreference createDefaultPreference(Long userId) {
        UserPreference pref = UserPreference.builder()
            .userId(userId)
            .favoriteGames(new ArrayList<>())
            .favoriteGenres(new ArrayList<>())
            .preferredLanguage("zh-CN")
            .responseStyle("详细")
            .detailLevel(3)
            .notificationSettings(new HashMap<>())
            .customSettings(new HashMap<>())
            .build();
        
        return preferenceRepository.save(pref);
    }
    
    /**
     * 转换为UserDTO
     */
    private UserDTO toUserDTO(User user) {
        return UserDTO.builder()
            .id(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .phone(user.getPhone())
            .nickname(user.getNickname())
            .avatar(user.getAvatar())
            .bio(user.getBio())
            .status(user.getStatus())
            .role(user.getRole())
            .roleName(getRoleName(user.getRole()))
            .permissions(getPermissions(user.getRole()))
            .roles(getRoles(user.getRole()))
            .createdAt(user.getCreatedAt())
            .lastLoginAt(user.getUpdatedAt())
            .build();
    }
    
    /**
     * 获取角色名称
     */
    private String getRoleName(Integer role) {
        return switch (role) {
            case 1 -> "普通用户";
            case 2 -> "VIP用户";
            case 3 -> "管理员";
            default -> "未知角色";
        };
    }
    
    /**
     * 获取权限列表
     */
    private Set<String> getPermissions(Integer role) {
        Set<String> permissions = new HashSet<>();
        permissions.add("user:read");
        permissions.add("user:update");
        
        if (role >= 2) {
            permissions.add("vip:access");
        }
        
        if (role >= 3) {
            permissions.add("admin:manage");
            permissions.add("system:config");
        }
        
        return permissions;
    }
    
    /**
     * 获取角色列表
     */
    private Set<String> getRoles(Integer role) {
        Set<String> roles = new HashSet<>();
        roles.add("ROLE_USER");
        
        if (role >= 2) {
            roles.add("ROLE_VIP");
        }
        
        if (role >= 3) {
            roles.add("ROLE_ADMIN");
        }
        
        return roles;
    }
}
