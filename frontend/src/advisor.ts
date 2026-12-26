import type { Message } from './api'
import type { BuildIds } from './build'
import type { Limit, Resolution } from './Performance'

export const USES = ['GAMING', 'STREAMING', 'EDITING', 'OFFICE'] as const
export type Use = (typeof USES)[number]
export const RESOLUTIONS: [Resolution, string][] = [['FHD', '1080p'], ['QHD', '1440p'], ['UHD', '4K']]
export const TARGETS = [60, 144, 240]
export const MAX_GAMES = 5
export const MIN_BUDGET = 100
export const MAX_BUDGET = 20_000

/** What the visitor asked the advisor for. */
export interface Ask { budget: number; use: Use; resolution: Resolution; games: string[]; target: number }
export interface Game { id: string; name: string }

export type Kind = 'BEST_VALUE' | 'BALANCED' | 'FASTEST'
export interface Suggested {
  kinds: Kind[]
  parts: BuildIds
  price: number
  games: { id: string; name: string; fps: number; limitedBy: Limit; target: number }[]
  reasons: Message[]
  drawbacks: Message[]
}
export interface Recommendation { builds: Suggested[]; minimum: number | null }
export interface Example { request: Ask; build: Suggested }

/** Only these are judged by FPS, so only these use the resolution, the games and the target. */
export const playsGames = (use: Use) => use === 'GAMING' || use === 'STREAMING'

/** The question as a page address, so results can be reloaded, bookmarked and sent. */
export function toQuery(ask: Ask) {
  const query = new URLSearchParams({ budget: String(ask.budget), use: ask.use.toLowerCase() })
  if (playsGames(ask.use)) {
    query.set('resolution', ask.resolution.toLowerCase())
    query.set('target', String(ask.target))
    if (ask.games?.length) query.set('games', ask.games.join(','))
  }
  return query.toString()
}

/** Reads the address. Anything missing or made up becomes the default. */
export function fromQuery(text: string): Ask {
  const query = new URLSearchParams(text)
  const budget = Math.round(Number(query.get('budget')))
  const use = query.get('use')?.toUpperCase() as Use
  const resolution = query.get('resolution')?.toUpperCase()
  const target = Number(query.get('target'))
  return {
    budget: budget >= MIN_BUDGET && budget <= MAX_BUDGET ? budget : 1500,
    use: USES.includes(use) ? use : 'GAMING',
    resolution: RESOLUTIONS.find(([key]) => key === resolution)?.[0] ?? 'FHD',
    games: [...new Set((query.get('games') ?? '').split(',').filter(Boolean))].slice(0, MAX_GAMES),
    target: TARGETS.includes(target) ? target : 144,
  }
}

const STORAGE = 'riglab.advisor'
/** The last question, for the form and for the FPS list in the configurator. */
export const lastAsk = () => fromQuery(localStorage.getItem(STORAGE) ?? '')
export const rememberAsk = (ask: Ask) => localStorage.setItem(STORAGE, toQuery(ask))
