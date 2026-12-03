import type { Direction, FloorRoom } from '../../types/floorDisplay'

const TIME_ZONE = 'Europe/Berlin'
export const DEFAULT_INTERVAL_SECONDS = 12
export const MIN_INTERVAL_SECONDS = 5
export const MAX_INTERVAL_SECONDS = 60
export const DEFAULT_REFRESH_SECONDS = 60
export const MIN_REFRESH_SECONDS = 5
export const MAX_REFRESH_SECONDS = 300
/** Longest wait after an HTTP 429, however large the server's Retry-After is. */
export const MAX_RETRY_AFTER_SECONDS = 300

const collator = new Intl.Collator('de', { numeric: true, sensitivity: 'base' })

/** Natural order of room names: digits as numbers (A.2 before A.10), case ignored. The input is not changed. */
export function sortRooms(rooms: readonly FloorRoom[]): FloorRoom[] {
  return [...rooms].sort((a, b) => collator.compare(a.name, b.name) || a.name.localeCompare(b.name))
}

const DIRECTIONS: Record<Direction, { arrow: string; word: string }> = {
  STRAIGHT: { arrow: '↑', word: 'geradeaus' },
  FRONT_RIGHT: { arrow: '↗', word: 'vorne rechts' },
  RIGHT: { arrow: '→', word: 'rechts' },
  BACK_RIGHT: { arrow: '↘', word: 'hinten rechts' },
  BEHIND: { arrow: '↓', word: 'hinter Ihnen' },
  BACK_LEFT: { arrow: '↙', word: 'hinten links' },
  LEFT: { arrow: '←', word: 'links' },
  FRONT_LEFT: { arrow: '↖', word: 'vorne links' },
}

/** Arrow and word of a direction: the word is always shown too, so the direction never depends on the arrow alone. */
export function directionView(direction: Direction): { arrow: string; word: string } {
  return DIRECTIONS[direction]
}

/** "14 m · ca. 15 Sek." / "90 m · ca. 2 Min." / "direkt hier" / "–" when there is no route. */
export function wayText(route: FloorRoom['route']): string {
  if (!route) return '–'
  if (route.meters < 1) return 'direkt hier'
  const meters = `${Math.round(route.meters)} m`
  if (route.seconds < 60) return `${meters} · ca. ${Math.max(5, Math.round(route.seconds / 5) * 5)} Sek.`
  return `${meters} · ca. ${Math.round(route.seconds / 60)} Min.`
}

export function statusText(status: FloorRoom['status']): string {
  return status === 'AVAILABLE' ? 'frei' : status === 'RESERVED' ? 'reserviert' : 'belegt'
}

/** Rooms per page from the available list height and the minimum row height; at least one. */
export function rowsPerPage(listHeight: number, rowHeight: number): number {
  if (!(listHeight > 0) || !(rowHeight > 0)) return 1
  return Math.max(1, Math.floor(listHeight / rowHeight))
}

/** Splits into evenly filled pages (ceil(n / pages) rows each); every item is on exactly one page. */
export function paginate<T>(items: readonly T[], perPage: number): T[][] {
  if (items.length === 0) return []
  const pages = Math.ceil(items.length / Math.max(1, perPage))
  const size = Math.ceil(items.length / pages)
  const result: T[][] = []
  for (let i = 0; i < items.length; i += size) result.push(items.slice(i, i + size))
  return result
}

/** Keeps the shown page when the page count changes, but never beyond the last page. */
export function clampPage(index: number, pageCount: number): number {
  if (pageCount <= 0) return 0
  return Math.min(Math.max(0, index), pageCount - 1)
}

export interface DisplayAddress {
  token: string | null
  intervalSeconds: number
  refreshSeconds: number
}

/**
 * Token, page-turn interval and data refresh from the URL fragment (never sent to a server):
 * `#token=…&interval=15&refresh=30`. `refresh` accepts whole numbers only, clamped to 5–300; anything else gives 60.
 */
export function parseFragment(hash: string): DisplayAddress {
  const params = new URLSearchParams(hash.replace(/^#/, ''))
  const rawToken = params.get('token')
  const token = rawToken && rawToken.trim() ? rawToken.trim() : null
  const requested = Number(params.get('interval'))
  const intervalSeconds = params.get('interval') && Number.isFinite(requested)
    ? Math.min(MAX_INTERVAL_SECONDS, Math.max(MIN_INTERVAL_SECONDS, Math.round(requested)))
    : DEFAULT_INTERVAL_SECONDS
  const rawRefresh = params.get('refresh')
  const refreshSeconds = rawRefresh !== null && /^\d+$/.test(rawRefresh)
    ? Math.min(MAX_REFRESH_SECONDS, Math.max(MIN_REFRESH_SECONDS, Number(rawRefresh)))
    : DEFAULT_REFRESH_SECONDS
  return { token, intervalSeconds, refreshSeconds }
}

const clockFormat = new Intl.DateTimeFormat('de-AT', { timeZone: TIME_ZONE, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const dateFormat = new Intl.DateTimeFormat('de-AT', {
  timeZone: TIME_ZONE, weekday: 'long', day: 'numeric', month: 'long', year: 'numeric',
})

/** HH:mm in Europe/Berlin. */
export function clockTime(date: Date): string {
  return clockFormat.format(date)
}

/** "DIENSTAG, 6. OKTOBER 2026". */
export function dateLabel(date: Date): string {
  return dateFormat.format(date).toUpperCase()
}
