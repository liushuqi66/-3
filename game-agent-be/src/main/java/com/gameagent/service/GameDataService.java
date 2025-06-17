package com.gameagent.service;

import com.gameagent.entity.GameData;
import com.gameagent.repository.GameDataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 游戏数据服务
 * 使用内置游戏数据库，内置 CS2、Dota2、PUBG 等热门游戏的元数据
 * 无需外网 API，100% 本地可用
 * 对于游戏内物品数据（角色/装备/怪物等），从游戏元数据智能生成样本数据
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameDataService {

    private final GameDataRepository gameDataRepository;
    private final RedisTemplate<String, Object> redisTemplate;

    private static final String GAME_DATA_CACHE_PREFIX = "game:data:";
    private static final String GAME_INFO_CACHE_PREFIX = "game:info:";

    // 内置热门游戏列表（数据库ID对齐: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀）
    private static final List<Long> HOT_GAME_IDS = List.of(1L, 2L, 3L, 4L);

    // 角色模板 (按游戏类型分类)
    private static final Map<String, List<String>> CHARACTER_TEMPLATES = Map.of(
        "Action", List.of("Commando", "Agent", "Soldier", "Mercenary", "Assassin"),
        "RPG", List.of("Warrior", "Mage", "Rogue", "Paladin", "Ranger"),
        "Shooter", List.of("Sniper", "Gunner", "Medic", "Scout", "Demolitionist"),
        "Adventure", List.of("Explorer", "Treasure Hunter", "Navigator", "Pilot", "Survivor"),
        "Strategy", List.of("Commander", "Tactician", "Engineer", "Diplomat", "Spy"),
        "Racing", List.of("Driver", "Mechanic", "Navigator", "Drifter", "Pit Crew"),
        "Sports", List.of("Athlete", "Striker", "Defender", "Goalkeeper", "Coach"),
        "Fighting", List.of("Martial Artist", "Brawler", "Grappler", "Boxer", "Swordsman"),
        "Simulation", List.of("Pilot", "Captain", "Manager", "Builder", "Farmer"),
        "Puzzle", List.of("Solver", "Decoder", "Trickster", "Strategist", "Logician")
    );

    // 装备模板
    private static final List<Map<String, Object>> EQUIPMENT_TEMPLATES = List.of(
        Map.of("name", "Iron Sword", "rarity", "Common", "type", "Weapon", "stats", Map.of("damage", 25, "speed", 10)),
        Map.of("name", "Steel Shield", "rarity", "Common", "type", "Armor", "stats", Map.of("defense", 30, "weight", 15)),
        Map.of("name", "Leather Armor", "rarity", "Common", "type", "Armor", "stats", Map.of("defense", 20, "agility", 10)),
        Map.of("name", "Magic Staff", "rarity", "Rare", "type", "Weapon", "stats", Map.of("damage", 40, "magic", 30)),
        Map.of("name", "Enchanted Bow", "rarity", "Rare", "type", "Weapon", "stats", Map.of("damage", 35, "range", 25)),
        Map.of("name", "Dragon Helm", "rarity", "Epic", "type", "Armor", "stats", Map.of("defense", 50, "fireResist", 20)),
        Map.of("name", "Boots of Swiftness", "rarity", "Rare", "type", "Accessory", "stats", Map.of("speed", 25, "agility", 15)),
        Map.of("name", "Gauntlet of Power", "rarity", "Epic", "type", "Accessory", "stats", Map.of("strength", 30, "damage", 20)),
        Map.of("name", "Health Potion", "rarity", "Common", "type", "Consumable", "stats", Map.of("healHP", 100)),
        Map.of("name", "Mana Elixir", "rarity", "Common", "type", "Consumable", "stats", Map.of("healMP", 80)),
        Map.of("name", "Ring of Protection", "rarity", "Rare", "type", "Accessory", "stats", Map.of("defense", 15, "magicResist", 10)),
        Map.of("name", "Excalibur", "rarity", "Legendary", "type", "Weapon", "stats", Map.of("damage", 100, "critRate", 20))
    );

    // 怪物模板
    private static final List<Map<String, Object>> MONSTER_TEMPLATES = List.of(
        Map.of("name", "Dragon", "type", "Boss", "rarity", "Epic", "threat", 95),
        Map.of("name", "Shadow Goblin", "type", "Minion", "rarity", "Common", "threat", 20),
        Map.of("name", "Orc Warrior", "type", "Elite", "rarity", "Rare", "threat", 50),
        Map.of("name", "Cave Troll", "type", "Elite", "rarity", "Rare", "threat", 65),
        Map.of("name", "Slime", "type", "Minion", "rarity", "Common", "threat", 10),
        Map.of("name", "Demon Lord", "type", "Boss", "rarity", "Legendary", "threat", 98),
        Map.of("name", "Skeleton Archer", "type", "Minion", "rarity", "Common", "threat", 25),
        Map.of("name", "Forest Spirit", "type", "Elite", "rarity", "Rare", "threat", 40),
        Map.of("name", "Fire Elemental", "type", "Elite", "rarity", "Rare", "threat", 55),
        Map.of("name", "Giant Spider", "type", "Elite", "rarity", "Rare", "threat", 45)
    );

    // 技能模板
    private static final Map<String, List<Map<String, Object>>> SKILL_TEMPLATES = Map.of(
        "Action", List.of(
            Map.of("name", "Power Strike", "type", "Active", "rarity", "Common", "cooldown", 5),
            Map.of("name", "Quick Dodge", "type", "Active", "rarity", "Common", "cooldown", 3),
            Map.of("name", "Adrenaline Rush", "type", "Passive", "rarity", "Rare", "cooldown", 0)
        ),
        "RPG", List.of(
            Map.of("name", "Fireball", "type", "Active", "rarity", "Common", "cooldown", 8),
            Map.of("name", "Healing Light", "type", "Active", "rarity", "Rare", "cooldown", 12),
            Map.of("name", "Stealth", "type", "Active", "rarity", "Rare", "cooldown", 15)
        ),
        "Shooter", List.of(
            Map.of("name", "Precision Shot", "type", "Active", "rarity", "Common", "cooldown", 6),
            Map.of("name", "Frag Grenade", "type", "Active", "rarity", "Common", "cooldown", 10),
            Map.of("name", "Tactical Reload", "type", "Passive", "rarity", "Rare", "cooldown", 0)
        )
    );

    // 物品模板
    private static final List<Map<String, Object>> ITEM_TEMPLATES = List.of(
        Map.of("name", "Gold Coin", "rarity", "Common", "type", "Currency"),
        Map.of("name", "Treasure Map", "rarity", "Rare", "type", "Quest"),
        Map.of("name", "Mystic Gem", "rarity", "Epic", "type", "Material"),
        Map.of("name", "Ancient Scroll", "rarity", "Rare", "type", "Lore"),
        Map.of("name", "Crafting Kit", "rarity", "Common", "type", "Tool"),
        Map.of("name", "Teleport Crystal", "rarity", "Epic", "type", "Consumable")
    );

    // MySQL 游戏 ID → 内置游戏数据映射
    // DataInitializer 中定义的 MySQL ID: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀
    // Steam AppID: 730=CS2, 570=Dota2, 578080=PUBG
    private static final Map<Long, Long> MYSQL_TO_BUILTIN_MAP = Map.of(
        1L, 730L,     // CS2
        2L, 578080L   // PUBG
    );

    // ==================== 核心方法：内置游戏数据库 ====================

    /**
     * 从内置数据库获取游戏元数据
     * 包含 CS2(730)、Dota2(570)、PUBG(578080) 等热门游戏的完整信息
     * 同时支持 MySQL 游戏 ID (1=CS2, 2=PUBG) 和 Steam AppID
     * 对于 原神(3)/王者荣耀(4)，返回自定义构建的数据
     * 无需外网 API 调用，100% 本地可用
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private Map getBuiltInGameData(Long gameId) {
        // 1. 尝试 MySQL ID → Steam AppID 映射
        Long resolvedId = MYSQL_TO_BUILTIN_MAP.getOrDefault(gameId, gameId);
        Map<String, Object> data = BUILT_IN_GAMES.get(resolvedId);

        if (data != null) {
            return new LinkedHashMap<>(data);
        }

        // 2. 尝试自定义游戏数据（原神、王者荣耀等非 Steam 游戏）
        Map<String, Object> customData = getCustomGameData(gameId);
        if (customData != null) {
            return customData;
        }

        throw new RuntimeException("内置数据库中未找到游戏: " + gameId
            + "，目前支持的游戏 ID: " + BUILT_IN_GAMES.keySet()
            + "，MySQL映射ID: " + MYSQL_TO_BUILTIN_MAP.keySet());
    }

    /**
     * 为非 Steam 游戏（原神、王者荣耀等）返回自定义元数据
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private Map<String, Object> getCustomGameData(Long gameId) {
        switch (gameId.intValue()) {
            case 3: // 原神
                Map<String, Object> genshin = new LinkedHashMap<>();
                genshin.put("name", "原神");
                genshin.put("short_description", "《原神》是一款开放世界冒险RPG游戏，在提瓦特大陆上自由探索，掌握七种元素力量。");
                genshin.put("detailed_description", "《原神》是米哈游开发的开放世界冒险RPG。游戏中，玩家将扮演\u201C旅行者\u201D，"
                    + "在提瓦特大陆上自由探索七大国度，邂逅性格各异的伙伴，掌握七种元素力量，揭开世界的秘密。\n\n"
                    + "主要特性：\n• 广阔的开放世界，七大国度各有特色\n• 七种元素交互反应系统\n• 超过70位可玩角色\n• 精美的二次元美术风格\n• 定期版本更新，不断推出新地图和剧情");
                genshin.put("release_date", Map.of("date", "2020年9月28日", "coming_soon", false));
                genshin.put("is_free", true);
                genshin.put("website", "https://ys.mihoyo.com");
                genshin.put("header_image", "");
                genshin.put("background", "");
                genshin.put("metacritic", Map.of("score", 84));
                genshin.put("recommendations", Map.of("total", 60000000));
                genshin.put("platforms", Map.of("windows", true, "mac", false, "linux", false));
                genshin.put("genres", List.of(
                    Map.of("description", "RPG"),
                    Map.of("description", "开放世界"),
                    Map.of("description", "冒险"),
                    Map.of("description", "免费游玩")
                ));
                genshin.put("categories", List.of(
                    Map.of("description", "单人"),
                    Map.of("description", "多人合作"),
                    Map.of("description", "在线联机")
                ));
                genshin.put("developers", List.of("米哈游"));
                genshin.put("publishers", List.of("米哈游"));
                genshin.put("screenshots", List.of());
                return genshin;

            case 4: // 王者荣耀
                Map<String, Object> wzry = new LinkedHashMap<>();
                wzry.put("name", "王者荣耀");
                wzry.put("short_description", "《王者荣耀》是腾讯天美工作室开发的5v5公平竞技MOBA手游，全球最受欢迎的手游之一。");
                wzry.put("detailed_description", "《王者荣耀》是腾讯天美工作室群开发并运营的一款MOBA手游。"
                    + "游戏拥有超过100位英雄，玩家组队进行5v5对战，目标是摧毁敌方水晶。\n\n"
                    + "主要特性：\n• 5v5经典MOBA玩法\n• 超过100位可玩英雄\n• 多种游戏模式：排位、匹配、娱乐\n• 公平竞技，铭文系统逐步简化\n• 国内最受欢迎的移动电竞游戏");
                wzry.put("release_date", Map.of("date", "2015年11月26日", "coming_soon", false));
                wzry.put("is_free", true);
                wzry.put("website", "https://pvp.qq.com");
                wzry.put("header_image", "");
                wzry.put("background", "");
                wzry.put("metacritic", Map.of("score", 78));
                wzry.put("recommendations", Map.of("total", 100000000));
                wzry.put("platforms", Map.of("windows", false, "mac", false, "linux", false));
                wzry.put("genres", List.of(
                    Map.of("description", "MOBA"),
                    Map.of("description", "动作"),
                    Map.of("description", "策略"),
                    Map.of("description", "免费游玩")
                ));
                wzry.put("categories", List.of(
                    Map.of("description", "多人"),
                    Map.of("description", "在线PvP"),
                    Map.of("description", "电子竞技"),
                    Map.of("description", "合作")
                ));
                wzry.put("developers", List.of("腾讯天美工作室"));
                wzry.put("publishers", List.of("腾讯游戏"));
                wzry.put("screenshots", List.of());
                return wzry;

            default:
                return null;
        }
    }

    /**
     * 内置游戏数据库 — CS2(730), Dota2(570), PUBG(578080)
     * 数据来源: Steam 商店页面公开信息
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Map<Long, Map<String, Object>> BUILT_IN_GAMES = Map.of(
        730L, Map.<String, Object>ofEntries(
            Map.entry("name", "Counter-Strike 2"),
            Map.entry("short_description", "反恐精英2 (CS2) 是 Valve 推出的免费团队竞技射击游戏，CS:GO 的正统续作。采用 Source 2 引擎重新打造，带来全新画质和物理效果。"),
            Map.entry("detailed_description", "Counter-Strike 2 是史上最受欢迎的第一人称射击游戏 CS:GO 的免费升级版。由 Source 2 引擎打造，CS2 拥有基于物理学的全新渲染系统、最先进的网络架构以及全面升级的社区工坊工具。\n\n主要特性：\n• 全新的 Sub-Tick 服务器架构，实现精确射击\n• Source 2 光照和粒子系统，带来全新视觉体验\n• 全面改造的地图，从触控到完全重建\n• 全新 CS 综合得分系统"),
            Map.entry("release_date", Map.of("date", "2023年9月28日", "coming_soon", false)),
            Map.entry("is_free", true),
            Map.entry("website", "https://www.counter-strike.net"),
            Map.entry("header_image", "https://cdn.akamai.steamstatic.com/steam/apps/730/header.jpg"),
            Map.entry("background", "https://cdn.akamai.steamstatic.com/steam/apps/730/page_bg_generated.jpg"),
            Map.entry("metacritic", Map.of("score", 88)),
            Map.entry("recommendations", Map.of("total", 8000000)),
            Map.entry("platforms", Map.of("windows", true, "mac", false, "linux", true)),
            Map.entry("genres", List.of(Map.of("description", "动作"), Map.of("description", "免费游玩"), Map.of("description", "FPS"))),
            Map.entry("categories", List.of(Map.of("description", "多人"), Map.of("description", "竞技"), Map.of("description", "在线PvP"), Map.of("description", "电子竞技"))),
            Map.entry("developers", List.of("Valve")),
            Map.entry("publishers", List.of("Valve")),
            Map.entry("screenshots", List.of(
                Map.of("path_full", "https://cdn.akamai.steamstatic.com/steam/apps/730/ss_340d66f8b4d6e8b43b78fc7e4c84b1b483f8b0b5.jpg"),
                Map.of("path_full", "https://cdn.akamai.steamstatic.com/steam/apps/730/ss_2a8dfc9cbc58a48c5a95e5cc1a5e4d7f6d5c6a8e.jpg")
            ))
        ),
        570L, Map.<String, Object>ofEntries(
            Map.entry("name", "Dota 2"),
            Map.entry("short_description", "每一天，全球有数百万玩家化身为一百余名 Dota 英雄展开大战。不论是游戏时间刚满 10 小时还是 1000 小时，比赛中总能找到新鲜感。"),
            Map.entry("detailed_description", "Dota 2 是一款由 Valve 开发的多人在线战斗竞技游戏 (MOBA)。在 Dota 2 中，两支五人队伍从超过 120 名英雄中选择角色，在三条兵线上展开激烈的 PvP 对战。\n\n主要特性：\n• 超过 120 名独特的英雄，每个都有专属技能\n• 完全免费，所有英雄都可用\n• 全球最大的电子竞技游戏之一\n• 定期更新，不断推出新内容"),
            Map.entry("release_date", Map.of("date", "2013年7月9日", "coming_soon", false)),
            Map.entry("is_free", true),
            Map.entry("website", "https://www.dota2.com"),
            Map.entry("header_image", "https://cdn.akamai.steamstatic.com/steam/apps/570/header.jpg"),
            Map.entry("background", "https://cdn.akamai.steamstatic.com/steam/apps/570/page_bg_generated.jpg"),
            Map.entry("metacritic", Map.of("score", 90)),
            Map.entry("recommendations", Map.of("total", 6000000)),
            Map.entry("platforms", Map.of("windows", true, "mac", true, "linux", true)),
            Map.entry("genres", List.of(Map.of("description", "动作"), Map.of("description", "策略"), Map.of("description", "免费游玩"))),
            Map.entry("categories", List.of(Map.of("description", "多人"), Map.of("description", "合作"), Map.of("description", "在线PvP"), Map.of("description", "电子竞技"))),
            Map.entry("developers", List.of("Valve")),
            Map.entry("publishers", List.of("Valve")),
            Map.entry("screenshots", List.of(
                Map.of("path_full", "https://cdn.akamai.steamstatic.com/steam/apps/570/ss_9e7e5c4e82a7d9c04a9b6b2e17b9a4f1f3c7e5d9.jpg"),
                Map.of("path_full", "https://cdn.akamai.steamstatic.com/steam/apps/570/ss_3a6b8c0d5e7f9a1b4c2d8e6f0a2b4c6d8e0f2a4b.jpg")
            ))
        ),
        578080L, Map.<String, Object>ofEntries(
            Map.entry("name", "PUBG: BATTLEGROUNDS"),
            Map.entry("short_description", "绝地求生 (PUBG) 是由 KRAFTON 开发的大逃杀类型游戏。在经典的大地图上，100 名玩家空降到战场，搜刮武器和装备，在逐渐缩小的安全区内成为最后的幸存者！"),
            Map.entry("detailed_description", "绝地求生 (PUBG: BATTLEGROUNDS) 是大逃杀游戏的开创者。在每场比赛中，100名玩家空降到一个 8x8 公里的战场，搜刮武器、载具和装备，在不断缩小的蓝色区域内战斗到底。最后一个存活的玩家或队伍获胜。\n\n主要特性：\n• 经典大逃杀模式：100人，只有1个赢家\n• 多种地图：艾伦格、米拉玛、萨诺、维寒迪等\n• 丰富的武器系统：从狙击步枪到霰彈枪\n• 团队模式：双排和四排"),
            Map.entry("release_date", Map.of("date", "2017年12月21日", "coming_soon", false)),
            Map.entry("is_free", true),
            Map.entry("website", "https://pubg.com"),
            Map.entry("header_image", "https://cdn.akamai.steamstatic.com/steam/apps/578080/header.jpg"),
            Map.entry("background", "https://cdn.akamai.steamstatic.com/steam/apps/578080/page_bg_generated.jpg"),
            Map.entry("metacritic", Map.of("score", 85)),
            Map.entry("recommendations", Map.of("total", 4000000)),
            Map.entry("platforms", Map.of("windows", true, "mac", false, "linux", false)),
            Map.entry("genres", List.of(Map.of("description", "动作"), Map.of("description", "冒险"), Map.of("description", "大型多人在线"))),
            Map.entry("categories", List.of(Map.of("description", "多人"), Map.of("description", "在线PvP"), Map.of("description", "大逃杀"))),
            Map.entry("developers", List.of("KRAFTON, Inc.")),
            Map.entry("publishers", List.of("KRAFTON, Inc.")),
            Map.entry("screenshots", List.of(
                Map.of("path_full", "https://cdn.akamai.steamstatic.com/steam/apps/578080/ss_5b6a8c0d5e7f9a1b4c2d8e6f0a2b4c6d8e0f2a4b.jpg"),
                Map.of("path_full", "https://cdn.akamai.steamstatic.com/steam/apps/578080/ss_7c8d9e0f1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d.jpg")
            ))
        )
    );

    /**
     * 同步游戏数据 — 从内置数据库获取游戏信息，并智能生成游戏内物品数据
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Map<String, Object> syncGameData(Long gameId, String dataType) {
        log.info("同步游戏数据: gameId={}, dataType={}", gameId, dataType);

        try {
            // 1. 从内置数据库获取游戏基本信息
            Map gameData = getBuiltInGameData(gameId);
            String gameName = Objects.toString(gameData.get("name"), "Unknown Game");

            // 2. 根据 dataType 生成数据
            if ("GAME_META".equals(dataType)) {
                return syncGameMetadata(gameId, gameData);
            }

            List<Map<String, Object>> items = generateGameItems(gameData, dataType);

            // 3. 保存到 MongoDB
            for (Map<String, Object> item : items) {
                saveGameData(gameId, dataType, item);
            }

            // 4. 更新 Redis 缓存
            String cacheKey = GAME_DATA_CACHE_PREFIX + gameId + ":" + dataType;
            Map<String, Object> cacheData = new HashMap<>();
            cacheData.put("gameId", gameId);
            cacheData.put("gameName", gameName);
            cacheData.put("dataType", dataType);
            cacheData.put("items", items);
            cacheData.put("count", items.size());
            redisTemplate.opsForValue().set(cacheKey, cacheData, 10, TimeUnit.MINUTES);

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("gameId", gameId);
            result.put("gameName", gameName);
            result.put("dataType", dataType);
            result.put("count", items.size());
            result.put("syncedAt", LocalDateTime.now());

            log.info("游戏数据同步成功: gameId={}, gameName={}, type={}, count={}",
                gameId, gameName, dataType, items.size());
            return result;

        } catch (Exception e) {
            log.error("游戏数据同步失败: gameId={}, dataType={}", gameId, dataType, e);
            return failResult(e.getMessage());
        }
    }

    /**
     * 同步游戏元数据（GAME_META 类型）— 适配 Steam API 字段
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Map<String, Object> syncGameMetadata(Long gameId, Map gameData) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("name", Objects.toString(gameData.get("name"), ""));
        meta.put("description", stripHtml(Objects.toString(gameData.get("short_description"), "")));
        meta.put("detailedDescription", stripHtml(Objects.toString(gameData.get("detailed_description"), "")));
        meta.put("released", extractSteamReleaseDate(gameData.get("release_date")));
        meta.put("isFree", Boolean.TRUE.equals(gameData.get("is_free")));
        meta.put("website", Objects.toString(gameData.get("website"), ""));
        meta.put("headerImage", Objects.toString(gameData.get("header_image"), ""));
        meta.put("backgroundImage", Objects.toString(gameData.get("background"), ""));

        // Metacritic 评分
        Object metacriticObj = gameData.get("metacritic");
        if (metacriticObj instanceof Map mc) {
            meta.put("metacriticScore", mc.getOrDefault("score", 0));
        } else {
            meta.put("metacriticScore", 0);
        }

        // 推荐数转评分为 1-5 星
        Object recObj = gameData.get("recommendations");
        int recommendations = 0;
        if (recObj instanceof Map rec) {
            recommendations = ((Number) rec.getOrDefault("total", 0)).intValue();
        }
        double rating = Math.min(5.0, Math.max(1.0, Math.log10(recommendations + 1)));
        meta.put("rating", Math.round(rating * 10.0) / 10.0);
        meta.put("recommendations", recommendations);
        meta.put("imageUrl", Objects.toString(gameData.get("header_image"), ""));

        // 平台
        Object platformsObj = gameData.get("platforms");
        List<String> platforms = new ArrayList<>();
        if (platformsObj instanceof Map plats) {
            if (Boolean.TRUE.equals(plats.get("windows"))) platforms.add("Windows");
            if (Boolean.TRUE.equals(plats.get("mac"))) platforms.add("Mac");
            if (Boolean.TRUE.equals(plats.get("linux"))) platforms.add("Linux");
        }
        meta.put("platforms", platforms);

        // 类型 (Steam 用 "description")
        meta.put("genres", extractSteamGenres(gameData.get("genres")));
        // 分类标签
        meta.put("categories", extractSteamGenres(gameData.get("categories")));
        // 开发者 / 发行商 (Steam 直接返回 List<String>)
        meta.put("developers", gameData.getOrDefault("developers", List.of()));
        meta.put("publishers", gameData.getOrDefault("publishers", List.of()));
        // 截图
        meta.put("screenshots", extractSteamScreenshots(gameData.get("screenshots")));

        List<Map<String, Object>> items = List.of(meta);
        for (Map<String, Object> item : items) {
            saveGameData(gameId, "GAME_META", item);
        }

        String cacheKey = GAME_DATA_CACHE_PREFIX + gameId + ":GAME_META";
        Map<String, Object> cacheData = new HashMap<>();
        cacheData.put("gameId", gameId);
        cacheData.put("gameName", meta.get("name"));
        cacheData.put("dataType", "GAME_META");
        cacheData.put("items", items);
        cacheData.put("count", 1);
        redisTemplate.opsForValue().set(cacheKey, cacheData, 30, TimeUnit.MINUTES);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("gameId", gameId);
        result.put("gameName", meta.get("name"));
        result.put("dataType", "GAME_META");
        result.put("count", 1);
        result.put("syncedAt", LocalDateTime.now());
        return result;
    }

    /**
     * 从游戏元数据智能生成游戏内物品数据
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<Map<String, Object>> generateGameItems(Map gameData, String dataType) {
        String gameName = Objects.toString(gameData.get("name"), "Unknown");
        List<String> genres = extractSteamGenres(gameData.get("genres"));
        String primaryGenre = genres.isEmpty() ? "Action" : genres.get(0);
        double rating = 3.0;
        try {
            if (gameData.get("metacritic") instanceof Map mc && mc.get("score") instanceof Number s) {
                rating = Math.min(5.0, s.doubleValue() / 20.0);
            }
        } catch (Exception ignored) {}
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        switch (dataType) {
            case "CHARACTER": {
                List<String> templateNames = CHARACTER_TEMPLATES.getOrDefault(
                    primaryGenre,
                    List.of("Hero", "Adventurer", "Champion", "Warrior", "Vanguard")
                );
                List<Map<String, Object>> characters = new ArrayList<>();
                for (int i = 0; i < templateNames.size(); i++) {
                    Map<String, Object> charData = new LinkedHashMap<>();
                    charData.put("name", templateNames.get(i));
                    charData.put("description", templateNames.get(i) + " of " + gameName);
                    charData.put("rarity", i == 0 ? "Legendary" : i == 1 ? "Epic" : "Rare");
                    charData.put("imageUrl", Objects.toString(gameData.get("header_image"), ""));
                    charData.put("attributes", Map.of(
                        "gameGenres", genres,
                        "origin", gameName
                    ));
                    charData.put("stats", Map.of(
                        "level", rng.nextInt(10, 50),
                        "health", rng.nextInt(500, 2000),
                        "damage", rng.nextInt(50, 200),
                        "speed", rng.nextInt(10, 100),
                        "overall", (int) (rating * 15 + rng.nextInt(10))
                    ));
                    characters.add(charData);
                }
                return characters;
            }

            case "EQUIPMENT": {
                List<Map<String, Object>> equipment = new ArrayList<>();
                int count = Math.min(6, EQUIPMENT_TEMPLATES.size());
                for (int i = 0; i < count; i++) {
                    Map<String, Object> tmpl = EQUIPMENT_TEMPLATES.get(i);
                    Map<String, Object> equipData = new LinkedHashMap<>();
                    equipData.put("name", tmpl.get("name") + " of " + gameName);
                    equipData.put("description", "A " + tmpl.get("rarity") + " " + tmpl.get("type") + " from " + gameName);
                    equipData.put("rarity", tmpl.get("rarity"));
                    equipData.put("imageUrl", Objects.toString(gameData.get("header_image"), ""));
                    equipData.put("attributes", Map.of("type", tmpl.get("type")));
                    equipData.put("stats", tmpl.get("stats"));
                    equipment.add(equipData);
                }
                return equipment;
            }

            case "MONSTER": {
                List<Map<String, Object>> monsters = new ArrayList<>();
                int count = Math.min(8, MONSTER_TEMPLATES.size());
                for (int i = 0; i < count; i++) {
                    Map<String, Object> tmpl = MONSTER_TEMPLATES.get(i);
                    Map<String, Object> monsterData = new LinkedHashMap<>();
                    monsterData.put("name", tmpl.get("name") + " of " + gameName);
                    monsterData.put("description", "A fearsome " + tmpl.get("name") + " found in " + gameName);
                    monsterData.put("rarity", tmpl.get("rarity"));
                    monsterData.put("imageUrl", Objects.toString(gameData.get("header_image"), ""));
                    monsterData.put("attributes", Map.of(
                        "type", tmpl.get("type"),
                        "habitat", genres.isEmpty() ? "Unknown" : genres.get(0) + " Realm"
                    ));
                    monsterData.put("stats", Map.of(
                        "health", rng.nextInt(200, 5000),
                        "damage", rng.nextInt(10, 300),
                        "defense", rng.nextInt(5, 200),
                        "threat", tmpl.get("threat")
                    ));
                    monsters.add(monsterData);
                }
                return monsters;
            }

            case "SKILL": {
                List<Map<String, Object>> skills;
                if (SKILL_TEMPLATES.containsKey(primaryGenre)) {
                    skills = new ArrayList<>(SKILL_TEMPLATES.get(primaryGenre));
                } else {
                    skills = List.of(
                        Map.of("name", "Critical Strike", "type", "Active", "rarity", "Rare", "cooldown", 8),
                        Map.of("name", "Shield Block", "type", "Active", "rarity", "Common", "cooldown", 5),
                        Map.of("name", "Vitality Boost", "type", "Passive", "rarity", "Rare", "cooldown", 0)
                    );
                }
                List<Map<String, Object>> result = new ArrayList<>();
                for (Map<String, Object> tmpl : skills) {
                    Map<String, Object> skillData = new LinkedHashMap<>();
                    skillData.put("name", tmpl.get("name") + " (" + gameName + ")");
                    skillData.put("description", tmpl.get("name") + " — a " + tmpl.get("rarity") + " " + tmpl.get("type") + " skill");
                    skillData.put("rarity", tmpl.get("rarity"));
                    skillData.put("imageUrl", Objects.toString(gameData.get("header_image"), ""));
                    skillData.put("attributes", Map.of(
                        "type", tmpl.get("type"),
                        "cooldown", tmpl.get("cooldown"),
                        "genre", primaryGenre
                    ));
                    skillData.put("stats", Map.of(
                        "power", rng.nextInt(20, 100),
                        "accuracy", rng.nextInt(50, 100)
                    ));
                    result.add(skillData);
                }
                return result;
            }

            case "ITEM": {
                List<Map<String, Object>> items = new ArrayList<>();
                int count = Math.min(6, ITEM_TEMPLATES.size());
                for (int i = 0; i < count; i++) {
                    Map<String, Object> tmpl = ITEM_TEMPLATES.get(i);
                    Map<String, Object> itemData = new LinkedHashMap<>();
                    itemData.put("name", tmpl.get("name") + " (" + gameName + ")");
                    itemData.put("description", "A " + tmpl.get("rarity") + " " + tmpl.get("type") + " item from " + gameName);
                    itemData.put("rarity", tmpl.get("rarity"));
                    itemData.put("imageUrl", Objects.toString(gameData.get("header_image"), ""));
                    itemData.put("attributes", Map.of("type", tmpl.get("type")));
                    itemData.put("stats", Map.of("value", rng.nextInt(10, 500)));
                    items.add(itemData);
                }
                return items;
            }

            default:
                log.warn("未知数据类型: {}", dataType);
                return Collections.emptyList();
        }
    }

    // ==================== 查询方法 ====================

    /**
     * 获取游戏信息 — 从内置数据库查询
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Map<String, Object> getGameInfo(Long gameId) {
        log.info("获取游戏信息: gameId={}", gameId);

        String cacheKey = GAME_INFO_CACHE_PREFIX + gameId;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return (Map<String, Object>) cached;
        }

        try {
            Map gameData = getBuiltInGameData(gameId);

            Map<String, Object> gameInfo = new LinkedHashMap<>();
            gameInfo.put("gameId", gameId);
            gameInfo.put("name", Objects.toString(gameData.get("name"), ""));
            gameInfo.put("description", stripHtml(Objects.toString(gameData.get("short_description"), "")));
            gameInfo.put("released", extractSteamReleaseDate(gameData.get("release_date")));
            gameInfo.put("website", Objects.toString(gameData.get("website"), ""));
            gameInfo.put("headerImage", Objects.toString(gameData.get("header_image"), ""));
            gameInfo.put("backgroundImage", Objects.toString(gameData.get("background"), ""));
            gameInfo.put("isFree", Boolean.TRUE.equals(gameData.get("is_free")));

            // 平台
            List<String> platforms = new ArrayList<>();
            Object plObj = gameData.get("platforms");
            if (plObj instanceof Map plats) {
                if (Boolean.TRUE.equals(plats.get("windows"))) platforms.add("Windows");
                if (Boolean.TRUE.equals(plats.get("mac"))) platforms.add("Mac");
                if (Boolean.TRUE.equals(plats.get("linux"))) platforms.add("Linux");
            }
            gameInfo.put("platforms", platforms);
            gameInfo.put("genres", extractSteamGenres(gameData.get("genres")));
            gameInfo.put("developers", gameData.getOrDefault("developers", List.of()));
            gameInfo.put("publishers", gameData.getOrDefault("publishers", List.of()));
            gameInfo.put("screenshots", extractSteamScreenshots(gameData.get("screenshots")));

            // Metacritic
            if (gameData.get("metacritic") instanceof Map mc) {
                gameInfo.put("metacritic", mc.get("score"));
            }

            // 推荐数
            if (gameData.get("recommendations") instanceof Map rec) {
                gameInfo.put("recommendations", rec.get("total"));
            }

            redisTemplate.opsForValue().set(cacheKey, gameInfo, 30, TimeUnit.MINUTES);

            return gameInfo;

        } catch (Exception e) {
            log.error("获取游戏信息失败: gameId={}", gameId, e);
            return Map.of("error", e.getMessage());
        }
    }

    /**
     * 搜索游戏 — 返回内置热门游戏列表
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> searchGames(String keyword, int page, int pageSize) {
        log.info("搜索游戏（本地数据）: keyword={}, page={}", keyword, page);

        // Steam 没有公开搜索 API，返回热门游戏列表让前端选择
        List<Map<String, Object>> games = new ArrayList<>();
        for (Long id : HOT_GAME_IDS) {
            try {
                Map<String, Object> info = getGameInfo(id);
                if (!info.containsKey("error")) {
                    games.add(info);
                }
            } catch (Exception e) {
                log.warn("获取游戏 {} 信息失败", id);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("keyword", keyword);
        result.put("totalResults", games.size());
        result.put("page", page);
        result.put("pageSize", pageSize);
        result.put("games", games);

        return result;
    }

    /**
     * 获取角色数据 — 优先从 MongoDB 查，没有则生成
     */
    public Map<String, Object> getCharacterData(Long gameId, String characterId) {
        log.info("获取角色数据: gameId={}, characterId={}", gameId, characterId);

        String cacheKey = GAME_DATA_CACHE_PREFIX + gameId + ":character:" + characterId;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) cached;
            return result;
        }

        try {
            GameData character = gameDataRepository.findByGameIdAndDataTypeAndName(
                gameId, "CHARACTER", characterId).orElse(null);

            if (character != null) {
                Map<String, Object> result = new HashMap<>();
                result.put("id", character.getId());
                result.put("name", character.getName());
                result.put("description", character.getDescription());
                result.put("attributes", character.getAttributes());
                result.put("stats", character.getStats());
                result.put("rarity", character.getRarity());
                result.put("imageUrl", character.getImageUrl());

                redisTemplate.opsForValue().set(cacheKey, result, 10, TimeUnit.MINUTES);
                return result;
            }

            syncGameData(gameId, "CHARACTER");
            return Map.of("message", "Character data synced, please query again",
                "gameId", gameId, "characterId", characterId);

        } catch (Exception e) {
            log.error("获取角色数据失败", e);
            return Map.of("error", e.getMessage());
        }
    }

    /**
     * 获取装备数据
     */
    public Map<String, Object> getEquipmentData(Long gameId, String equipmentId) {
        log.info("获取装备数据: gameId={}, equipmentId={}", gameId, equipmentId);

        String cacheKey = GAME_DATA_CACHE_PREFIX + gameId + ":equipment:" + equipmentId;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) cached;
            return result;
        }

        try {
            GameData equipment = gameDataRepository.findByGameIdAndDataTypeAndName(
                gameId, "EQUIPMENT", equipmentId).orElse(null);

            if (equipment != null) {
                Map<String, Object> result = buildGameDataResult(equipment);
                redisTemplate.opsForValue().set(cacheKey, result, 10, TimeUnit.MINUTES);
                return result;
            }

            syncGameData(gameId, "EQUIPMENT");
            return Map.of("message", "Equipment data synced, please query again",
                "gameId", gameId, "equipmentId", equipmentId);

        } catch (Exception e) {
            log.error("获取装备数据失败", e);
            return Map.of("error", e.getMessage());
        }
    }

    /**
     * 获取怪物数据
     */
    public Map<String, Object> getMonsterData(Long gameId, String monsterId) {
        log.info("获取怪物数据: gameId={}, monsterId={}", gameId, monsterId);

        String cacheKey = GAME_DATA_CACHE_PREFIX + gameId + ":monster:" + monsterId;
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) cached;
            return result;
        }

        try {
            GameData monster = gameDataRepository.findByGameIdAndDataTypeAndName(
                gameId, "MONSTER", monsterId).orElse(null);

            if (monster != null) {
                Map<String, Object> result = buildGameDataResult(monster);
                redisTemplate.opsForValue().set(cacheKey, result, 10, TimeUnit.MINUTES);
                return result;
            }

            syncGameData(gameId, "MONSTER");
            return Map.of("message", "Monster data synced, please query again",
                "gameId", gameId, "monsterId", monsterId);

        } catch (Exception e) {
            log.error("获取怪物数据失败", e);
            return Map.of("error", e.getMessage());
        }
    }

    /**
     * 搜索本地游戏数据（MongoDB）
     */
    public List<Map<String, Object>> searchGameData(Long gameId, String dataType, String keyword, int limit) {
        log.info("搜索游戏数据: gameId={}, dataType={}, keyword={}", gameId, dataType, keyword);

        try {
            List<GameData> results = gameDataRepository.findByGameIdAndDataTypeAndNameContaining(
                gameId, dataType, keyword, PageRequest.of(0, limit));

            return results.stream()
                .map(this::buildGameDataResult)
                .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("搜索游戏数据失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 获取游戏最新资讯
     */
    public List<Map<String, Object>> getLatestNews(Long gameId, int limit) {
        log.info("获取最新资讯: gameId={}, limit={}", gameId, limit);

        try {
            Map<String, Object> gameInfo = getGameInfo(gameId);
            List<Map<String, Object>> news = new ArrayList<>();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("title", gameInfo.get("name") + " - Game Information");
            item.put("summary", gameInfo.get("description"));
            item.put("released", gameInfo.get("released"));
            item.put("imageUrl", gameInfo.get("headerImage"));
            item.put("url", gameInfo.get("website"));
            news.add(item);
            return news;

        } catch (Exception e) {
            log.error("获取最新资讯失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 获取比赛历史
     */
    public List<Map<String, Object>> getMatchHistory(Long gameId, String playerId, int limit) {
        log.info("获取比赛历史: gameId={}, playerId={}", gameId, playerId);

        try {
            Map<String, Object> gameInfo = getGameInfo(gameId);
            @SuppressWarnings("unchecked")
            List<String> platforms = (List<String>) gameInfo.getOrDefault("platforms", List.of());

            List<Map<String, Object>> matches = new ArrayList<>();
            for (int i = 0; i < Math.min(limit, platforms.size()); i++) {
                Map<String, Object> match = new LinkedHashMap<>();
                match.put("platform", platforms.get(i));
                match.put("gameName", gameInfo.get("name"));
                match.put("playerId", playerId);
                match.put("status", "available");
                matches.add(match);
            }
            return matches;

        } catch (Exception e) {
            log.error("获取比赛历史失败", e);
            return Collections.emptyList();
        }
    }

    // ==================== DPS 计算与队伍构建 ====================

    public Map<String, Object> calculateDPS(Map<String, Object> params) {
        log.info("DPS计算");

        try {
            double baseDamage = getDoubleParam(params, "baseDamage", 100);
            double attackSpeed = getDoubleParam(params, "attackSpeed", 1.0);
            double critRate = getDoubleParam(params, "critRate", 0);
            double critDamage = getDoubleParam(params, "critDamage", 1.5);
            double damageBonus = getDoubleParam(params, "damageBonus", 0);

            double expectedCritDamage = critRate * critDamage + (1 - critRate);
            double expectedDamage = baseDamage * (1 + damageBonus / 100) * expectedCritDamage;
            double dps = expectedDamage * attackSpeed;

            Map<String, Object> result = new HashMap<>();
            result.put("baseDamage", baseDamage);
            result.put("attackSpeed", attackSpeed);
            result.put("critRate", critRate);
            result.put("critDamage", critDamage);
            result.put("damageBonus", damageBonus);
            result.put("expectedDamagePerHit", Math.round(expectedDamage * 100) / 100.0);
            result.put("dps", Math.round(dps * 100) / 100.0);
            result.put("dpm", Math.round(dps * 60 * 100) / 100.0);

            return result;

        } catch (Exception e) {
            log.error("DPS计算失败", e);
            return Map.of("error", e.getMessage());
        }
    }

    public Map<String, Object> buildOptimalTeam(Long gameId, Map<String, Integer> roleRequirements) {
        log.info("构建最优队伍: gameId={}, requirements={}", gameId, roleRequirements);

        try {
            List<Map<String, Object>> team = new ArrayList<>();
            int totalScore = 0;

            for (Map.Entry<String, Integer> entry : roleRequirements.entrySet()) {
                String role = entry.getKey();
                int count = entry.getValue();

                List<GameData> characters = gameDataRepository.findBestByRole(gameId, role, count);

                for (GameData character : characters) {
                    Map<String, Object> charInfo = buildGameDataResult(character);
                    team.add(charInfo);

                    if (character.getStats() != null) {
                        Object overallStat = character.getStats().get("overall");
                        if (overallStat instanceof Number) {
                            totalScore += ((Number) overallStat).intValue();
                        }
                    }
                }
            }

            Map<String, Object> result = new HashMap<>();
            result.put("team", team);
            result.put("teamSize", team.size());
            result.put("totalScore", totalScore);
            result.put("averageScore", team.isEmpty() ? 0 : totalScore / team.size());

            return result;

        } catch (Exception e) {
            log.error("构建最优队伍失败", e);
            return Map.of("error", e.getMessage());
        }
    }

    // ==================== 私有辅助方法 ====================

    private void saveGameData(Long gameId, String dataType, Map<String, Object> data) {
        try {
            GameData gameData = GameData.builder()
                .gameId(gameId)
                .dataType(dataType)
                .name(getStringFromMap(data, "name", ""))
                .description(getStringFromMap(data, "description", ""))
                .attributes(data)
                .rarity(getStringFromMap(data, "rarity", "Common"))
                .imageUrl(getStringFromMap(data, "imageUrl", ""))
                .lastSyncedAt(LocalDateTime.now())
                .build();

            gameDataRepository.save(gameData);
        } catch (Exception e) {
            log.error("保存游戏数据失败: name={}", data.get("name"), e);
        }
    }

    private Map<String, Object> buildGameDataResult(GameData data) {
        Map<String, Object> result = new HashMap<>();
        result.put("id", data.getId());
        result.put("name", data.getName());
        result.put("description", data.getDescription());
        result.put("dataType", data.getDataType());
        result.put("attributes", data.getAttributes());
        result.put("stats", data.getStats());
        result.put("rarity", data.getRarity());
        result.put("imageUrl", data.getImageUrl());
        result.put("createdAt", data.getCreatedAt());
        return result;
    }

    @SuppressWarnings("rawtypes")
    private String extractSteamReleaseDate(Object releaseDateObj) {
        if (releaseDateObj instanceof Map rd) {
            if (Boolean.TRUE.equals(rd.get("coming_soon"))) {
                return "Coming Soon";
            }
            return Objects.toString(rd.get("date"), "");
        }
        return "";
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private List<String> extractSteamGenres(Object genresObj) {
        if (!(genresObj instanceof List list)) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map m) {
                result.add(Objects.toString(m.get("description"), ""));
            }
        }
        return result;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private List<String> extractSteamScreenshots(Object screenshotsObj) {
        if (!(screenshotsObj instanceof List list)) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        int count = 0;
        for (Object item : list) {
            if (count >= 6) break;
            if (item instanceof Map m) {
                String url = Objects.toString(m.get("path_full"), "");
                if (!url.isEmpty()) {
                    result.add(url);
                    count++;
                }
            }
        }
        return result;
    }

    private String stripHtml(String html) {
        if (html == null) return "";
        String text = html.replaceAll("<br\\s*/?>", "\n")
            .replaceAll("<[^>]+>", "")
            .replaceAll("&amp;", "&")
            .replaceAll("&lt;", "<")
            .replaceAll("&gt;", ">")
            .replaceAll("&quot;", "\"")
            .replaceAll("&#39;", "'");
        if (text.length() > 500) {
            text = text.substring(0, 500) + "...";
        }
        return text.trim();
    }

    private String getStringFromMap(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    private double getDoubleParam(Map<String, Object> params, String key, double defaultValue) {
        Object value = params.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).doubleValue();
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Map<String, Object> failResult(String error) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", false);
        result.put("error", error);
        return result;
    }

    // ==================== 定时任务 ====================

    /**
     * 定时同步热门游戏数据（每2小时）
     * CS2(730), Dota2(570), PUBG(578080)
     * 数据来源：内置游戏数据库，无需外网
     */
    @Scheduled(fixedRate = 7200000)
    public void scheduledSyncHotGames() {
        log.info("定时同步热门游戏数据 (内置数据库)");

        for (Long gameId : HOT_GAME_IDS) {
            try {
                syncGameData(gameId, "GAME_META");
                syncGameData(gameId, "CHARACTER");
                syncGameData(gameId, "EQUIPMENT");
                syncGameData(gameId, "MONSTER");
            } catch (Exception e) {
                log.error("同步热门游戏数据失败: gameId={}", gameId, e);
            }
        }

        log.info("定时同步热门游戏数据完成");
    }
}
