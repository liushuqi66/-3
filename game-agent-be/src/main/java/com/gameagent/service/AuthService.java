package com.gameagent.service;

import com.gameagent.dto.*;
import com.gameagent.entity.RefreshToken;
import com.gameagent.entity.User;
import com.gameagent.exception.AuthenticationException;
import com.gameagent.exception.UserException;
import com.gameagent.repository.RefreshTokenRepository;
import com.gameagent.repository.UserRepository;
import com.gameagent.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 认证授权服务
 * 提供用户注册、登录、令牌管理等核心功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {
    
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final RedisTemplate<String, Object> redisTemplate;
    
    /**
     * 用户注册
     * @param request 注册请求
     * @return 认证响应
     */
    @Transactional(rollbackFor = Exception.class)
    public AuthResponse register(RegisterRequest request) {
        log.info("用户注册请求: username={}", request.getUsername());
        
        // 验证用户名唯一性
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new UserException("用户名已存在");
        }
        
        // 验证邮箱唯一性
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new UserException("邮箱已被注册");
        }
        
        // 创建用户
        User user = User.builder()
            .username(request.getUsername())
            .password(passwordEncoder.encode(request.getPassword()))
            .email(request.getEmail())
            .phone(request.getPhone())
            .nickname(request.getNickname() != null ? request.getNickname() : request.getUsername())
            .status(1)
            .role(1)
            .build();
        
        user = userRepository.save(user);
        log.info("用户创建成功: userId={}", user.getId());
        
        // 生成令牌
        return generateTokens(user, null);
    }
    
    /**
     * 用户登录
     * @param request 登录请求
     * @return 认证响应
     */
    @Transactional(rollbackFor = Exception.class)
    public AuthResponse login(LoginRequest request) {
        log.info("用户登录请求: username={}", request.getUsername());
        
        // 查找用户
        User user = userRepository.findByUsername(request.getUsername())
            .orElseThrow(() -> new AuthenticationException("用户名或密码错误"));
        
        // 验证密码
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            log.warn("登录失败-密码错误: username={}", request.getUsername());
            throw new AuthenticationException("用户名或密码错误");
        }
        
        // 验证用户状态
        if (user.getStatus() != 1) {
            throw new AuthenticationException("账户已被禁用");
        }
        
        // 更新最后登录时间
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        
        log.info("用户登录成功: userId={}", user.getId());
        
        // 生成令牌
        return generateTokens(user, null);
    }
    
    /**
     * 刷新令牌
     * @param refreshToken 刷新令牌
     * @return 认证响应
     */
    @Transactional(rollbackFor = Exception.class)
    public AuthResponse refreshToken(String refreshToken) {
        log.info("刷新令牌请求");

        // 验证刷新令牌
        RefreshToken storedToken = refreshTokenRepository.findByToken(refreshToken)
            .orElseThrow(() -> new AuthenticationException("无效的刷新令牌"));

        // 检查令牌状态
        if (storedToken.getStatus() != 1) {
            throw new AuthenticationException("刷新令牌已失效");
        }

        // 检查是否过期
        if (storedToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            storedToken.setStatus(2);  // 已过期
            refreshTokenRepository.save(storedToken);
            throw new AuthenticationException("刷新令牌已过期");
        }

        // 获取用户
        User user = userRepository.findById(storedToken.getUserId())
            .orElseThrow(() -> new AuthenticationException("用户不存在"));

        // 先删除旧刷新令牌记录（物理删除，避免后续插入的 jti 冲突）
        refreshTokenRepository.deleteByToken(refreshToken);

        // 生成新令牌
        return generateTokens(user, storedToken.getDeviceId());
    }
    
    /**
     * 退出登录
     * @param token 访问令牌
     */
    @Transactional(rollbackFor = Exception.class)
    public void logout(String token) {
        log.info("用户退出登录");
        
        // 从令牌中提取用户ID
        Long userId = jwtTokenProvider.extractUserId(token);
        
        // 撤销所有刷新令牌
        refreshTokenRepository.updateStatusByUserId(userId, 0);
        
        // 将访问令牌加入黑名单
        String blacklistKey = "token:blacklist:" + token;
        redisTemplate.opsForValue().set(blacklistKey, userId, 
            jwtTokenProvider.getAccessTokenExpiration(), TimeUnit.MILLISECONDS);
        
        log.info("用户退出登录成功: userId={}", userId);
    }
    
    /**
     * 验证令牌
     * @param token 访问令牌
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        try {
            // 检查是否在黑名单
            String blacklistKey = "token:blacklist:" + token;
            if (Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey))) {
                return false;
            }
            
            // 验证令牌
            return jwtTokenProvider.validateToken(token);
        } catch (Exception e) {
            log.error("令牌验证失败: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * 撤销用户所有令牌
     * @param userId 用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void revokeAllTokens(Long userId) {
        log.info("撤销用户所有令牌: userId={}", userId);
        
        // 撤销所有刷新令牌
        refreshTokenRepository.updateStatusByUserId(userId, 0);
        
        // 清除用户相关的缓存
        Set<String> keys = redisTemplate.keys("token:*:" + userId);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
    
    /**
     * 从令牌中提取用户ID
     * @param token 访问令牌
     * @return 用户ID
     */
    public Long extractUserId(String token) {
        return jwtTokenProvider.extractUserId(token);
    }
    
    /**
     * 生成令牌
     * @param user 用户
     * @param deviceId 设备ID
     * @return 认证响应
     */
    private AuthResponse generateTokens(User user, String deviceId) {
        // 生成访问令牌
        String accessToken = jwtTokenProvider.generateAccessToken(user);
        
        // 生成刷新令牌
        String refreshToken = jwtTokenProvider.generateRefreshToken(user);
        
        // 保存刷新令牌
        RefreshToken tokenEntity = RefreshToken.builder()
            .userId(user.getId())
            .token(refreshToken)
            .deviceId(deviceId)
            .status(1)
            .expiresAt(LocalDateTime.now().plusDays(7))
            .build();
        refreshTokenRepository.save(tokenEntity);
        
        // 构建用户DTO
        UserDTO userDTO = UserDTO.builder()
            .id(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .phone(user.getPhone())
            .nickname(user.getNickname())
            .avatar(user.getAvatar())
            .status(user.getStatus())
            .role(user.getRole())
            .roleName(getRoleName(user.getRole()))
            .createdAt(user.getCreatedAt())
            .build();
        
        return AuthResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .expiresIn(jwtTokenProvider.getAccessTokenExpiration() / 1000)
            .refreshExpiresIn(jwtTokenProvider.getRefreshTokenExpiration() / 1000)
            .user(userDTO)
            .issuedAt(LocalDateTime.now())
            .expiresAt(LocalDateTime.now().plusSeconds(jwtTokenProvider.getAccessTokenExpiration() / 1000))
            .build();
    }
    
    /**
     * 获取角色名称
     * @param role 角色ID
     * @return 角色名称
     */
    private String getRoleName(Integer role) {
        return switch (role) {
            case 1 -> "普通用户";
            case 2 -> "VIP用户";
            case 3 -> "管理员";
            default -> "未知角色";
        };
    }
}
