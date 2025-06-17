package com.gameagent.controller;

import com.gameagent.service.GameDataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 游戏数据控制器
 * 提供游戏信息、角色、装备、资讯等查询功能
 */
@Slf4j
@RestController
@RequestMapping("/api/game")
@RequiredArgsConstructor
public class GameController {

    private final GameDataService gameDataService;

    /**
     * 获取游戏信息
     * GET /api/game/{gameId}
     */
    @GetMapping("/{gameId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getGameInfo(
            @PathVariable Long gameId) {
        log.info("获取游戏信息: gameId={}", gameId);
        try {
            Map<String, Object> gameInfo = gameDataService.getGameInfo(gameId);
            return ApiResponse.success(gameInfo, "获取成功");
        } catch (Exception e) {
            log.error("获取游戏信息失败: gameId={}", gameId, e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取角色信息
     * GET /api/game/{gameId}/characters/{characterId}
     */
    @GetMapping("/{gameId}/characters/{characterId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCharacter(
            @PathVariable Long gameId,
            @PathVariable String characterId) {
        log.info("获取角色信息: gameId={}, characterId={}", gameId, characterId);
        try {
            Map<String, Object> character = gameDataService.getCharacterData(gameId, characterId);
            return ApiResponse.success(character, "获取成功");
        } catch (Exception e) {
            log.error("获取角色信息失败: gameId={}, characterId={}", gameId, characterId, e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 搜索游戏数据
     * GET /api/game/{gameId}/search?dataType=X&keyword=Y
     */
    @GetMapping("/{gameId}/search")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> search(
            @PathVariable Long gameId,
            @RequestParam String dataType,
            @RequestParam String keyword,
            @RequestParam(defaultValue = "20") int limit) {
        log.info("搜索游戏数据: gameId={}, dataType={}, keyword={}", gameId, dataType, keyword);
        try {
            List<Map<String, Object>> results = gameDataService.searchGameData(gameId, dataType, keyword, limit);
            return ApiResponse.success(results, "搜索成功");
        } catch (Exception e) {
            log.error("搜索游戏数据失败: gameId={}", gameId, e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取游戏最新资讯
     * GET /api/game/{gameId}/news?limit=10
     */
    @GetMapping("/{gameId}/news")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getLatestNews(
            @PathVariable Long gameId,
            @RequestParam(defaultValue = "10") int limit) {
        log.info("获取最新资讯: gameId={}, limit={}", gameId, limit);
        try {
            List<Map<String, Object>> news = gameDataService.getLatestNews(gameId, limit);
            return ApiResponse.success(news, "获取成功");
        } catch (Exception e) {
            log.error("获取最新资讯失败: gameId={}", gameId, e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取装备信息
     * GET /api/game/{gameId}/equipment/{equipmentId}
     */
    @GetMapping("/{gameId}/equipment/{equipmentId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getEquipment(
            @PathVariable Long gameId,
            @PathVariable String equipmentId) {
        log.info("获取装备信息: gameId={}, equipmentId={}", gameId, equipmentId);
        try {
            Map<String, Object> equipment = gameDataService.getEquipmentData(gameId, equipmentId);
            return ApiResponse.success(equipment, "获取成功");
        } catch (Exception e) {
            log.error("获取装备信息失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 获取怪物信息
     * GET /api/game/{gameId}/monsters/{monsterId}
     */
    @GetMapping("/{gameId}/monsters/{monsterId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMonster(
            @PathVariable Long gameId,
            @PathVariable String monsterId) {
        log.info("获取怪物信息: gameId={}, monsterId={}", gameId, monsterId);
        try {
            Map<String, Object> monster = gameDataService.getMonsterData(gameId, monsterId);
            return ApiResponse.success(monster, "获取成功");
        } catch (Exception e) {
            log.error("获取怪物信息失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 搜索游戏列表
     * GET /api/game/search?keyword=X
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Map<String, Object>>> searchGames(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        log.info("搜索游戏列表: keyword={}", keyword);
        try {
            Map<String, Object> results = gameDataService.searchGames(keyword, page, pageSize);
            return ApiResponse.success(results, "搜索成功");
        } catch (Exception e) {
            log.error("搜索游戏列表失败", e);
            return ApiResponse.error(e.getMessage());
        }
    }
}
