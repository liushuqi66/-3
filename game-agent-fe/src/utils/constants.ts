/**
 * 游戏常量配置 - 与后端 t_game 表 ID 对齐
 * 数据库ID: 1=CS2, 2=PUBG, 3=原神, 4=王者荣耀
 */

export interface GameConfig {
  id: number
  name: string
  shortName: string
  description: string
  icon: string
  category: string
}

export const AVAILABLE_GAMES: GameConfig[] = [
  {
    id: 1,
    name: 'CS2',
    shortName: 'CS2',
    description: '经典团队竞技FPS射击游戏',
    icon: '🎯',
    category: 'FPS',
  },
  {
    id: 2,
    name: 'PUBG',
    shortName: 'PUBG',
    description: '大逃杀游戏，百人绝地求生',
    icon: '🏝️',
    category: '大逃杀',
  },
  {
    id: 3,
    name: '原神',
    shortName: '原神',
    description: '开放世界冒险RPG',
    icon: '🌟',
    category: 'RPG',
  },
  {
    id: 4,
    name: '王者荣耀',
    shortName: '王者',
    description: '5v5 MOBA竞技手游',
    icon: '⚔️',
    category: 'MOBA',
  },
]

/** 根据游戏ID获取游戏名称 */
export function getGameNameById(id: number): string {
  const game = AVAILABLE_GAMES.find((g) => g.id === id)
  return game?.name || '未知游戏'
}

/** 根据游戏ID获取游戏配置 */
export function getGameById(id: number): GameConfig | undefined {
  return AVAILABLE_GAMES.find((g) => g.id === id)
}

/** 知识库分类（包含"全部"用于筛选） */
export const KNOWLEDGE_CATEGORIES = ['攻略', '数据', '技巧', '新闻'] as const
export const KNOWLEDGE_CATEGORIES_WITH_ALL = ['全部', ...KNOWLEDGE_CATEGORIES]

/** 知识库分类颜色映射 */
export const CATEGORY_COLOR_MAP: Record<string, string> = {
  '攻略': 'green',
  '数据': 'blue',
  '视频': 'purple',
  '技巧': 'orange',
  '新闻': 'cyan',
}

/** 游戏ID颜色映射 */
export const GAME_COLOR_MAP: Record<number, string> = {
  1: 'volcano',
  2: 'orange',
  3: 'green',
  4: 'blue',
}

/** 审核状态映射 */
export const REVIEW_STATUS_MAP: Record<number, { label: string; color: string }> = {
  0: { label: '待审核', color: 'orange' },
  1: { label: '已通过', color: 'green' },
  2: { label: '已驳回', color: 'red' },
}

/** 热门游戏扩展数据（用于首页展示） */
export interface HotGameDisplay {
  id: number
  name: string
  players: string
  icon: string
  desc: string
}
export const HOT_GAMES_DISPLAY: HotGameDisplay[] = [
  { id: 1, name: 'CS2', players: '全球800万+', icon: '🔫', desc: '经典团队竞技FPS' },
  { id: 2, name: 'PUBG', players: '全球400万+', icon: '🎯', desc: '大逃杀游戏开创者' },
  { id: 3, name: '原神', players: '全球6000万+', icon: '✨', desc: '开放世界冒险RPG' },
  { id: 4, name: '王者荣耀', players: '中国1亿+', icon: '👑', desc: '5v5公平竞技MOBA' },
]

/** 游戏类型选项 */
export const GAME_CATEGORY_OPTIONS = ['RPG', 'MOBA', 'FPS', '大逃杀', '策略', '卡牌', '动作'] as const
