package com.gameagent.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 兜底知识库服务
 * 当 LLM 不可用时，提供基于关键词匹配的游戏知识回答
 * 覆盖系统内置游戏：CS2(730)、Dota2(570)、PUBG(578080)、原神(1)及通用游戏问题
 */
@Slf4j
@Service
public class FallbackKnowledgeService {

    /**
     * 根据游戏ID和输入获取兜底回答
     * @param input 用户输入
     * @param gameId 会话游戏ID
     * @return 回答，无匹配返回 null
     */
    public String getFallbackResponse(String input, Long gameId) {
        if (input == null || input.trim().isEmpty()) return null;
        String query = input.trim().toLowerCase();

        // === 分支 A：会话已绑定具体游戏 ===
        // 此时严格按 gameId 分发回答，绝不通过用户输入中的游戏关键词匹配
        // 避免 CS2/PUBG/原神/王者等自由关键词匹配绕过 gameId 约束
        if (gameId != null && gameId > 0) {
            return getFallbackByGameId(query, gameId);
        }

        // === 分支 B：未绑定游戏（无 gameId）===
        // 此时才允许按用户输入中的游戏关键词匹配
        if (containsAny(query, "cs2", "csgo", "cs:go", "反恐精英")) {
            return getCS2Response(query);
        }
        if (containsAny(query, "dota2", "dota ", "刀塔")) {
            return getDota2Response(query);
        }
        if (containsAny(query, "pubg", "绝地求生", "吃鸡")) {
            return getPUBGResponse(query);
        }
        if (containsAny(query, "原神", "genshin")) {
            return getGenshinResponse(query);
        }
        if (containsAny(query, "王者荣耀", "王者", "农药")) {
            return getWZRYResponse(query);
        }
        if (containsAny(query, "英雄联盟", "lol", "league")) {
            return getLOLResponse(query);
        }

        // 通用游戏推荐
        if (containsAny(query, "什么游戏好", "推荐游戏", "好玩", "有哪些游戏")) {
            return getGeneralGameRecommendations();
        }

        // 通用游戏攻略问题
        if (containsAny(query, "攻略", "怎么打", "怎么玩", "怎么过", "通关", "任务", "副本")) {
            return getGeneralStrategyHint(gameId);
        }

        return null;
    }

    /**
     * 基于明确 gameId 的兜底回答分发（会话已绑定游戏时使用）
     * 严格按游戏域回答，禁止跨游戏
     */
    private String getFallbackByGameId(String query, Long gameId) {
        int gid = gameId.intValue();

        if (containsAny(query, "角色", "人物", "英雄", "有哪些", "职业", "干员")) {
            return switch (gid) {
                case 1 -> getCS2Response("武器");
                case 2 -> getPUBGResponse("武器");
                case 3 -> getGenshinResponse("角色");
                case 4 -> getWZRYResponse("英雄");
                default -> getStrictDomainUnknownResponse(gameId);
            };
        }
        if (containsAny(query, "武器", "装备", "出装", "配装", "枪", "道具")) {
            return switch (gid) {
                case 1 -> getCS2Response("武器");
                case 2 -> getPUBGResponse("武器");
                case 3 -> getGenshinResponse("武器");
                case 4 -> getWZRYResponse("装备");
                default -> getStrictDomainUnknownResponse(gameId);
            };
        }
        if (containsAny(query, "怎么打", "怎么玩", "技巧", "新手", "攻略", "上分", "打法")) {
            return switch (gid) {
                case 1 -> getCS2Response("新手攻略");
                case 2 -> getPUBGResponse("新手攻略");
                case 3 -> getGenshinResponse("新手攻略");
                case 4 -> getWZRYResponse("新手攻略");
                default -> getStrictDomainUnknownResponse(gameId);
            };
        }
        if (containsAny(query, "地图", "点位", "路线", "跳点", "资源")) {
            return switch (gid) {
                case 1 -> getCS2Response("地图");
                case 2 -> getPUBGResponse("地图");
                default -> getStrictDomainUnknownResponse(gameId);
            };
        }

        // 通用兜底：根据 gameId 返回该游戏简介
        if (containsAny(query, "什么游戏", "是什么", "类型", "介绍", "玩法")) {
            return switch (gid) {
                case 1 -> getCS2Response("介绍");
                case 2 -> getPUBGResponse("介绍");
                case 3 -> getGenshinResponse("介绍");
                case 4 -> getWZRYResponse("介绍");
                default -> getStrictDomainUnknownResponse(gameId);
            };
        }

        // 当前会话已绑定具体游戏，但问题无法匹配任何关键词：
        // 严格按当前游戏域回答，禁止跳到其他游戏
        return getStrictDomainUnknownResponse(gameId);
    }

    /**
     * 根据 MySQL 游戏 ID 返回游戏名称
     * DataInitializer 中定义的 ID: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀
     * gameId 为 null 时返回"当前游戏"，不默认任何游戏
     */
    private String getGameNameById(Long gameId) {
        if (gameId == null) return "当前游戏";
        return switch (gameId.intValue()) {
            case 1 -> "CS2";
            case 2 -> "PUBG";
            case 3 -> "原神";
            case 4 -> "王者荣耀";
            default -> "当前游戏";
        };
    }

    /**
     * 严格按当前游戏域返回"我不知道"提示
     * 禁止跨游戏回答，避免 CS2 问题跳到原神等错误场景
     */
    private String getStrictDomainUnknownResponse(Long gameId) {
        String gameName = getGameNameById(gameId);
        return String.format("""
            抱歉，我暂时无法回答这个关于 **%s** 的问题 🤔

            我当前是 **%s** 专属攻略助手，如果你问的是其他游戏，请切换到对应游戏的智能体。

            **你可以尝试这样问**：
            %s

            或者上传相关攻略文档到我的知识库，我就能回答更具体的问题！
            """, gameName, gameName, getGamePromptExamples(gameId));
    }

    /**
     * 根据 gameId 返回引导提问示例
     */
    private String getGamePromptExamples(Long gameId) {
        if (gameId == null) return "- 这个游戏的角色/英雄有哪些？\n- 新手怎么入门？\n- 常用装备/武器推荐？";
        return switch (gameId.intValue()) {
            case 1 -> "- CS2 常用武器有哪些？\n- CS2 怎么练枪？\n- 沙漠灰/荒漠迷城怎么打？";
            case 2 -> "- PUBG 哪些枪好用？\n- PUBG 海岛图怎么打？\n- 跳伞选哪里？";
            case 3 -> "- 原神有哪些角色？\n- 原神怎么配队？\n- 原神是什么类型游戏？";
            case 4 -> "- 王者荣耀有哪些英雄？\n- 王者荣耀新手怎么玩？\n- 王者荣耀出装推荐？";
            default -> "- 这个游戏的角色/英雄有哪些？\n- 新手怎么入门？\n- 常用装备/武器推荐？";
        };
    }

    // ===== CS2 =====
    private String getCS2Response(String query) {
        if (containsAny(query, "武器", "枪", "装备", "道具")) {
            return """
                ## CS2 常用武器与装备

                **步枪（主力武器）**
                - **AK-47**（T）：伤害高、一枪爆头，CS标志性步枪
                - **M4A4 / M4A1-S**（CT）：CT主力，精准稳定
                - **Galil / Famas**：经济局步枪选择

                **狙击枪**
                - **AWP**：一枪致命，4750$ 高价高回报
                - **SSG 08（鸟狙）**：1700$ 机动性强

                **冲锋枪 / 手枪**
                - **MAC-10 / MP9**：ECO局强起、近战强势
                - **沙漠之鹰**：高伤害手枪，ECO翻盘利器
                - **USP-S / Glock-18**：默认手枪

                **必备投掷物**
                - 烟雾弹：封视线、过点
                - 闪光弹：配合队友突破
                - 燃烧瓶/火：阻敌、清拐角
                - 手雷：补伤害

                **购买优先级**：护甲+头盔 > 主武器 > 投掷物 > 拆弹器/钳子
                """;
        }
        if (containsAny(query, "地图", "点位", "mirage", "dust2", "inferno", "overpass", "nuke", "ancient",
                "沙漠灰", "荒漠迷城", "炼狱小镇", "死亡游乐园", "核子危机", "远古遗迹")) {
            return """
                ## CS2 地图基础

                **经典竞技地图**
                - **Dust II**：最经典地图，中路对狙、A大/小道控制
                - **Mirage 荒漠迷城**：A/B两点，中路连接，CT控制阳台关键
                - **Inferno 炼狱小镇**：香蕉道争夺激烈，B点易守难攻
                - **Overpass 死亡游乐园**：A/B两点，垂直空间多
                - **Nuke 核子危机**：上下两层，外场与铁板关键
                - **Ancient 远古遗迹**：较新地图，视线复杂

                **通用要点**
                - 进攻方：默认控图 → 信息收集 → 爆弹一波
                - 防守方：前顶拿信息 → 回防协防 → 交叉火力
                - 多使用烟雾弹和闪光弹配合队友
                """;
        }
        if (containsAny(query, "怎么练枪", "练枪", "瞄准", "枪法", "爆头")) {
            return """
                ## CS2 练枪指南

                **每日练习内容**
                1. **aim_botz / Yprac**：静态瞄准、甩枪、急停
                2. **死亡竞赛（Deathmatch）**：实战反应和定位
                3. **压枪练习**：AK前7发、M4前10发弹道控制
                4. **预瞄训练**：Yprac 预瞄图，练习常见枪位

                **核心技巧**
                - **急停**：松开方向键/反向按立即停下再开枪
                - **预瞄**：准星提前放在敌人可能出现的位置
                - **压枪**：向下拉鼠标补偿后坐力
                - **小身位PEEK**：不要大拉出去对枪
                - **经济管理**：学会ECO和强起时机

                枪法是基础，但意识和配合更重要。
                """;
        }
        if (containsAny(query, "新手", "入门", "攻略", "怎么玩", "技巧")) {
            return """
                ## CS2 新手入门攻略

                **基础设置**
                - 鼠标灵敏度：建议 400-800 DPI，游戏内 1.5-3.0
                - 关闭鼠标加速，保持手腕/手臂一致
                - 小地图调大，显示全图信息

                **游戏模式**
                - 先玩 **死亡竞赛** 熟悉枪感
                - 再玩 **竞技模式** 5v5（需要2级）
                - 休闲模式适合了解地图和模式

                **核心意识**
                1. **听声音**：脚步、换弹、切枪声都是信息
                2. **看小地图**：队友死亡位置=敌人位置
                3. **不要静步 everywhere**：该摸时摸，该拉时拉
                4. **学会报点**：敌人数量、位置、血量
                5. **别省投掷物**：烟雾闪光大用处

                先专精一张地图（推荐 Mirage 或 Dust2），再扩展。
                """;
        }
        return """
            ## CS2（Counter-Strike 2）简介

            **CS2** 是 Valve 开发的经典 FPS 竞技游戏，是 CS:GO 的升级版。

            - **类型**：第一人称射击（FPS）、团队竞技
            - **平台**：PC（Steam）
            - **核心玩法**：5v5 爆破模式，T方安放炸弹，CT方阻止或拆除
            - **竞技要素**：枪法、战术、经济管理、团队配合
            - **段位系统**：从白银到全球精英（GE）

            我可以帮你解答 CS2 的武器、地图、练枪、战术等问题，随时问我！
            """;
    }

    // ===== Dota2 =====
    private String getDota2Response(String query) {
        if (containsAny(query, "英雄", "角色", "人物", "有哪些", "英雄分类")) {
            return """
                ## Dota2 英雄与位置

                **按主属性分类**
                - **力量英雄**：斧王、潮汐猎人、半人马、玛尔斯、斯温（前排/开团）
                - **敏捷英雄**：幻影刺客、敌法师、幽鬼、恐怖利刃、卓尔游侠（核心Carry）
                - **智力英雄**：祈求者、莉娜、水晶室女、拉席克、暗影萨满（法系/辅助）

                **位置划分**
                - **1号位 Carry**：后期核心，需要发育
                - **2号位 Mid**：中单节奏点
                - **3号位 Offlane**：劣势路抗压+开团
                - **4号位 Roamer**：游走辅助，gank+视野
                - **5号位 Hard Support**：保人+买眼+团队装

                新手建议从力量型辅助（如斧王、潮汐）或简单Carry（斯温、龙骑士）开始。
                """;
        }
        if (containsAny(query, "装备", "出装", "道具", "物品")) {
            return """
                ## Dota2 装备基础

                **核心装备类型**
                - **BKB（黑皇杖）**：魔法免疫，核心必备
                - **跳刀（Blink Dagger）**：瞬间位移，开团神器
                - **相位鞋/动力鞋**：移动速度和属性
                - **魔棒/魔杖**：恢复生命值和魔法值
                - **先锋盾/挑战头巾**：前期肉装

                **辅助装备**
                - **诡计之雾**：隐身抓人
                - **岗哨守卫/侦查守卫**：视野控制
                - **梅肯斯姆/洞察烟斗**：团队回复/魔抗

                **出装思路**
                - 1号位：发育装 → 输出装 → 生存装
                - 2号位：节奏装 → 输出/控制
                - 3号位：团队装/跳刀开团
                - 4/5号位：眼、粉、辅助道具优先
                """;
        }
        if (containsAny(query, "新手", "入门", "攻略", "怎么玩", "技巧")) {
            return """
                ## Dota2 新手入门攻略

                **基础目标**
                - 推掉敌方基地（远古遗迹）获胜
                - 补刀获取金币，击杀英雄获得经验和金钱

                **新手推荐英雄**
                - 斯温（Sven）：简单暴力的力量Carry
                - 龙骑士（Dragon Knight）：能抗能打
                - 水晶室女（Crystal Maiden）：辅助，光环团队回蓝
                - 潮汐猎人（Tidehunter）：大招团控，容错高

                **关键机制**
                1. **正反补**：补掉己方小兵可阻止对方获得金钱经验
                2. **拉野**：控制兵线，获得额外资源
                3. **买活**：后期关键英雄可以花钱立即复活
                4. **信使**：运送装备，自动运送可设置
                5. **TP（回城卷轴）**：及时支援其他路

                先打人机熟悉技能和装备，再匹配普通模式。
                """;
        }
        if (containsAny(query, "地图", "兵线", "符文", "神符", "肉山")) {
            return """
                ## Dota2 地图要点

                **兵线**
                - 上、中、下三路兵线
                - 正反补控制兵线位置
                - 防御塔保护己方兵线推进

                **神符**
                - **赏金神符**：提供团队金钱
                - **强化神符**（每分钟刷新）：加速、双倍伤害、隐身、奥术、回复等
                - 控符是中单和辅助的重要任务

                **肉山（Roshan）**
                - 地图中央的强大中立生物
                - 击杀后掉落 **不朽之守护**（复活盾）
                - 后期控制肉山是获胜关键

                **视野**
                - 真假眼控制河道、肉山坑、野区入口
                - 视野是抓人和防抓的基础
                """;
        }
        return """
            ## Dota2 简介

            **Dota2** 是 Valve 开发的多人在线战术竞技游戏（MOBA）。

            - **类型**：MOBA、RTS+RPG元素
            - **平台**：PC（Steam）
            - **核心玩法**：5v5 对战，摧毁敌方基地获胜
            - **特色**：120+英雄、复杂机制、深度策略、大型电竞赛事TI
            - **段位系统**：先锋、卫士、中军、统帅、传奇、万古流芳、超凡入圣、冠绝一世

            我可以帮你解答 Dota2 英雄、装备、位置、新手攻略等问题！
            """;
    }

    // ===== PUBG =====
    private String getPUBGResponse(String query) {
        if (containsAny(query, "武器", "枪", "装备")) {
            return """
                ## PUBG 武器推荐

                **突击步枪（AR）**
                - **M416**：满配后稳定，新手友好
                - **Beryl M762**：伤害高、后坐力大，近战强势
                - **AKM**：762口径高伤害，中近距离强

                **精准射手步枪（DMR）**
                - **Mini-14**：稳定连点
                - **SLR**：高伤害，需配件
                - **Mk14**：空投武器，全自动模式凶悍

                **狙击步枪（SR）**
                - **Kar98k**：经典栓狙，二级头一枪死
                - **M24**：性能优于98k
                - **AWM**：空投最强栓狙

                **配件优先级**
                - 步枪：补偿器 > 垂直握把 > 扩容弹匣 > 枪托
                - 狙击：消音器/补偿器 > 托腮板 > 扩容

                **防具**
                - 三级头/甲最强，二级是常规装备
                """;
        }
        if (containsAny(query, "地图", "跳点", "跳伞", "资源点")) {
            return """
                ## PUBG 地图与跳伞

                **经典地图**
                - **Erangel 艾伦格**：最经典海岛图，资源均衡
                - **Miramar 米拉玛**：沙漠图，远距离作战多
                - **Sanhok 萨诺**：小地图，节奏快
                - **Vikendi 维寒迪**：雪地图，中距离作战
                - **Taego 泰戈**：韩国地图，复活机制

                **跳伞选点**
                - **刚枪点**：P城、军事基地、学校、皮卡多
                - **发育点**：野区、小村庄
                - **根据航线选择**：远距离点降落早开伞

                **运营思路**
                1. 落地搜装备 → 2. 卡圈边/占中心 → 3. 控制视野 → 4. 决赛圈决战
                """;
        }
        if (containsAny(query, "新手", "入门", "攻略", "怎么玩", "技巧")) {
            return """
                ## PUBG 新手入门攻略

                **基础设置**
                - 灵敏度：建议低灵敏度提升压枪稳定性
                - 开镜模式：推荐按住开镜
                - 画面设置：帧率优先，视野距离调高

                **核心技巧**
                1. **压枪**：AK/M762 向下拉鼠标，M416 相对好压
                2. **听声辨位**：耳机比鼠标更重要
                3. **利用掩体**：不要站在空旷地带
                4. **跑毒时机**：提前进圈，卡圈边打 Late Rotate
                5. **投掷物**：烟雾弹救人/转移，手雷攻楼

                **射击模式**
                - B：单发（远距离）
                - V：全自动（近战）
                - 学会根据距离切换

                先打团队竞技熟悉枪感，再打经典模式练习运营。
                """;
        }
        if (containsAny(query, "压枪", "灵敏度", "设置")) {
            return """
                ## PUBG 压枪与灵敏度设置

                **灵敏度建议（参考）**
                - 常规灵敏度：35-50
                - 开镜灵敏度：30-40
                - 4倍镜灵敏度：20-30
                - 8倍镜灵敏度：10-15
                - 以自己能稳定压枪为准，因人而异

                **压枪技巧**
                - 枪口上跳时匀速向下拉鼠标
                - 前10发最稳，后面散射大
                - 蹲姿/趴姿后坐力更小
                - 使用补偿器+垂直握把显著降低后坐力

                **练习方法**
                - 训练场对着墙扫射，看弹道分布
                - 团队竞技模式实战练习
                """;
        }
        return """
            ## PUBG 简介

            **PUBG（PlayerUnknown's Battlegrounds）** 是大逃杀类型射击游戏的开创者。

            - **类型**：大逃杀、战术竞技
            - **平台**：PC、主机、移动端（和平精英）
            - **核心玩法**：100人跳伞搜装备，生存到最后
            - **特色**：真实弹道、载具系统、毒圈收缩、团队配合
            - **模式**：单排、双排、四排、竞技模式

            我可以帮你解答 PUBG 的武器、跳伞、压枪、战术等问题！
            """;
    }

    // ===== 原神 =====
    private String getGenshinResponse(String query) {
        if (containsAny(query, "角色", "人物", "英雄")) {
            return """
                ## 原神主要角色一览

                原神中众多可玩角色按元素分类：

                **🔥 火元素**：迪卢克、胡桃、宵宫、可莉、香菱、班尼特
                **💧 水元素**：达达利亚、夜兰、神里绫人、心海、莫娜、行秋
                **⚡ 雷元素**：雷电将军、八重神子、刻晴、菲谢尔、北斗
                **❄️ 冰元素**：神里绫华、甘雨、优菈、申鹤、迪奥娜
                **🌿 草元素**：纳西妲、提纳里、艾尔海森、柯莱、瑶瑶
                **🌀 风元素**：温迪、魈、枫原万叶、流浪者、琴
                **🪨 岩元素**：钟离、荒泷一斗、阿贝多、凝光、诺艾尔

                不同元素可触发蒸发、融化、激化、绽放等反应，是配队核心。
                """;
        }
        if (containsAny(query, "配队", "队伍", "阵容", "搭配")) {
            return """
                ## 原神常见配队思路

                **反应队核心思路**
                - 主C + 副C + 增伤辅助 + 生存位

                **经典配队**
                - **雷国队**：雷电将军 + 行秋 + 香菱 + 班尼特（造价低、伤害高）
                - **永冻队**：神里绫华 + 申鹤 + 万叶 + 心海
                - **胡桃蒸发队**：胡桃 + 行秋 + 钟离 + 夜兰
                - **草反应队**：纳西妲 + 行秋 + 久岐忍 + 灵活位

                **配队原则**
                1. 元素反应是伤害核心
                2. 保证充能循环
                3. 有治疗或护盾保证生存
                4. 根据敌人抗性调整阵容
                """;
        }
        return """
            ## 原神简介

            **原神**是米哈游开发的开放世界动作角色扮演游戏。

            - **类型**：开放世界 ARPG
            - **平台**：PC、PS4/PS5、iOS、Android
            - **特色**：七种元素交互、自由探索、角色切换战斗
            - **核心玩法**：探索提瓦特大陆、收集培养角色、挑战副本BOSS

            我可以帮你解答原神的角色、配队、圣遗物、攻略等问题！
            """;
    }

    // ===== 王者荣耀 =====
    private String getWZRYResponse(String query) {
        if (containsAny(query, "英雄", "人物", "角色")) {
            return """
                ## 王者荣耀英雄分类

                **🗡️ 战士**：吕布、花木兰、关羽、铠、李信、马超
                **🛡️ 坦克**：廉颇、张飞、白起、猪八戒、盾山、牛魔
                **⚔️ 刺客**：李白、韩信、兰陵王、阿轲、镜、澜
                **🔮 法师**：貂蝉、妲己、安琪拉、王昭君、上官婉儿
                **🏹 射手**：鲁班七号、后羿、孙尚香、马可波罗、公孙离
                **💚 辅助**：蔡文姬、瑶、明世隐、大乔、孙膑、庄周

                每个英雄都有独特技能和定位，根据队伍需求选择。
                """;
        }
        return """
            ## 王者荣耀简介

            **王者荣耀**是腾讯天美工作室开发的 MOBA 手游。

            - **类型**：MOBA
            - **平台**：iOS、Android
            - **模式**：5v5王者峡谷、3v3、1v1、娱乐模式
            - **核心玩法**：选择英雄配合队友摧毁敌方水晶
            - **段位系统**：青铜到王者

            我可以帮你解答王者荣耀的英雄、出装、打法等问题！
            """;
    }

    // ===== 英雄联盟 =====
    private String getLOLResponse(String query) {
        if (containsAny(query, "英雄", "人物", "角色")) {
            return """
                ## 英雄联盟英雄分类

                **🗡️ 上单**：剑姬、诺手、纳尔、奥恩、青钢影
                **🌲 打野**：盲僧、赵信、男枪、豹女、猪妹
                **🔮 中单**：亚索、劫、阿狸、辛德拉、妖姬
                **🏹 ADC**：金克斯、薇恩、卡莎、卢锡安、女警
                **💚 辅助**：锤石、风女、璐璐、洛、日女

                版本强势英雄会随更新变化，以上为经典常青英雄。
                """;
        }
        return """
            ## 英雄联盟简介

            **英雄联盟（League of Legends）** 是 Riot Games 开发的 MOBA 竞技网游。

            - **类型**：MOBA
            - **平台**：PC
            - **模式**：召唤师峡谷5v5、极地大乱斗、云顶之弈
            - **核心玩法**：选择英雄与队友配合摧毁敌方基地
            - **特色**：全球最大电竞赛事体系，每年一届S赛

            我可以帮你解答英雄联盟的英雄、出装、符文、打法等问题！
            """;
    }

    // ===== 通用 =====
    private String getGeneralGameRecommendations() {
        return """
            ## 热门游戏推荐

            **🎯 FPS射击**
            - CS2：经典竞技射击，强调枪法和配合
            - PUBG：大逃杀吃鸡，生存+战术

            **⚔️ MOBA**
            - 英雄联盟：经典PC MOBA
            - 王者荣耀：移动端MOBA
            - Dota2：硬核竞技MOBA

            **🌟 开放世界/ARPG**
            - 原神：二次元开放世界
            - 艾尔登法环：魂系开放世界
            - 赛博朋克2077：科幻都市RPG

            **🏃 动作冒险**
            - 只狼：拼刀核心
            - 黑神话：悟空：国产3A动作
            - 鬼泣5：华丽连招

            告诉我你喜欢的类型，我可以推荐更具体的游戏和攻略！
            """;
    }

    private String getGeneralStrategyHint(Long gameId) {
        String gameName = getGameNameById(gameId);
        return String.format("""
            ## %s 攻略咨询

            你问的是攻略类问题，但可以再具体一点，我会给更精准的回答：

            **试试这样问**：
            - %s 新手怎么入门？
            - %s 常用武器/装备有哪些？
            - %s 怎么上分/提高水平？
            - %s 这张地图/这个模式怎么打？

            说出具体场景，我就能给你详细攻略！
            """, gameName, gameName, gameName, gameName, gameName);
    }

    /**
     * 检测用户输入是否明显涉及其他游戏（跨游戏问题）
     * 返回检测到的其他游戏 MySQL ID，未检测到返回 null
     */
    private Long detectOtherGame(String input, Long currentGameId) {
        Map<Long, List<String>> gameKeywords = Map.of(
            1L, List.of("cs2", "csgo", "cs:go", "反恐精英", "沙漠灰", "荒漠迷城", "dust2", "mirage"),
            2L, List.of("pubg", "绝地求生", "吃鸡"),
            3L, List.of("原神", "genshin", "提瓦特"),
            4L, List.of("王者荣耀", "王者", "农药", "王者峡谷"),
            5L, List.of("英雄联盟", "lol", "league", "召唤师峡谷"),
            6L, List.of("dota2", "dota ", "刀塔")
        );

        for (Map.Entry<Long, List<String>> entry : gameKeywords.entrySet()) {
            Long gid = entry.getKey();
            if (gid.equals(currentGameId)) continue;
            for (String kw : entry.getValue()) {
                if (input.contains(kw.toLowerCase())) {
                    return gid;
                }
            }
        }
        return null;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }
}
