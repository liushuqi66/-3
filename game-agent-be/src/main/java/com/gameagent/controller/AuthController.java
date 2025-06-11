package com.gameagent.controller;

import com.gameagent.dto.*;
import com.gameagent.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        log.info("注册请求: username={}", request.getUsername());
        try {
            AuthResponse response = authService.register(request);
            return ApiResponse.success(response, "注册成功");
        } catch (Exception e) {
            log.error("注册失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        log.info("登录请求: username={}", request.getUsername());
        try {
            AuthResponse response = authService.login(request);
            return ApiResponse.success(response, "登录成功");
        } catch (Exception e) {
            log.error("登录失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@RequestBody Map<String, String> request) {
        log.info("刷新令牌请求");
        try {
            String refreshToken = request.get("refreshToken");
            if (refreshToken == null || refreshToken.isEmpty()) {
                return ApiResponse.error("刷新令牌不能为空");
            }
            AuthResponse response = authService.refreshToken(refreshToken);
            return ApiResponse.success(response, "令牌刷新成功");
        } catch (Exception e) {
            log.error("令牌刷新失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@RequestHeader("Authorization") String authHeader) {
        log.info("退出登录请求");
        try {
            String token = authHeader.replace("Bearer ", "");
            authService.logout(token);
            return ApiResponse.success(null, "退出登录成功");
        } catch (Exception e) {
            log.error("退出登录失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/validate")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> validateToken(
            @RequestHeader("Authorization") String authHeader) {
        try {
            String token = authHeader.replace("Bearer ", "");
            boolean valid = authService.validateToken(token);
            return ApiResponse.success(Map.of("valid", valid), "验证完成");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
