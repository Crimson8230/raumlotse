const TIME_ZONE = 'Europe/Berlin'

const timeFormat = new Intl.DateTimeFormat('de-AT', {
  timeZone: TIME_ZONE, hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
})
const weekdayFormat = new Intl.DateTimeFormat('de-AT', { timeZone: TIME_ZONE, weekday: 'short' })
const dayFormat = new Intl.DateTimeFormat('en-CA', { timeZone: TIME_ZONE })

/** HH:mm in the server's time zone (Europe/Berlin), independent of the browser's zone. */
export function time(iso: string): string {
  return timeFormat.format(new Date(iso))
}

export function timeRange(start: string, end: string): string {
  return `${time(start)}–${time(end)}`
}

/** Time of a later event; with a short weekday when it is not on the same day as the current one. */
export function nextTime(iso: string, now: Date): string {
  const sameDay = dayFormat.format(new Date(iso)) === dayFormat.format(now)
  return sameDay ? time(iso) : `${weekdayFormat.format(new Date(iso)).replace('.', '')} ${time(iso)}`
}

/** Position in the day strip (08:00 to 20:00) as a percentage, clamped. */
export function stripPercent(iso: string): number {
  const [h, m] = time(iso).split(':').map(Number)
  const minutes = h * 60 + m
  return Math.min(100, Math.max(0, ((minutes - 8 * 60) / (12 * 60)) * 100))
}

export interface TitleLayout {
  /** Font size in px: shrinks stepwise on one line; from the last step on the name wraps (max. two lines) and ends with "…". */
  size: number
  wrap: boolean
}

/**
 * Same order as the e-ink image (contracts/door-sign-layout.md): 64 → 56 → 48 → 40 px on one line, then 36 px wrapped
 * into two lines, then cut with an ellipsis (done by CSS line clamping). The thresholds approximate the text widths of
 * the Java renderer for the 364 px wide title area.
 */
export function titleLayout(name: string): TitleLayout {
  const length = name.length
  if (length <= 10) return { size: 64, wrap: false }
  if (length <= 11) return { size: 56, wrap: false }
  if (length <= 13) return { size: 48, wrap: false }
  if (length <= 16) return { size: 40, wrap: false }
  return { size: 36, wrap: true }
}
