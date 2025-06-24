package com.gameagent.controller;

import com.gameagent.dto.DashboardStatsDTO;
import com.gameagent.service.DashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仪表盘控制器
 * 提供首页统计数据API
 */
@Slf4j
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /**
     * 获取仪表盘统计数据
     * 返回当前用户的对话次数、AI回复次数，以及系统知识条目总数
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<DashboardStatsDTO>> getStats() {
        log.info("获取仪表盘统计数据");
        try {
            Long userId = getCurrentUserId();
            DashboardStatsDTO stats = dashboardService.getUserStats(userId);
            return ApiResponse.success(stats, "获取成功");
        } catch (Exception e) {
            log.error("获取仪表盘统计数据失败", e);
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
