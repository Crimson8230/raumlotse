import { describe, expect, it } from 'vitest'
import { nextTime, stripPercent, time, timeRange, titleLayout } from './doorSignLogic'

describe('door sign logic', () => {
  it('formats times in Europe/Berlin whatever the browser zone is', () => {
    expect(time('2026-12-03T08:30:00Z')).toBe('09:30')
    expect(time('2026-07-03T08:30:00Z')).toBe('10:30')
    expect(timeRange('2026-12-03T08:30:00Z', '2026-12-03T10:30:00Z')).toBe('09:30–11:30')
  })

  it('adds a short weekday for events on another day', () => {
    const now = new Date('2026-12-03T09:00:00Z')
    expect(nextTime('2026-12-03T12:00:00Z', now)).toBe('13:00')
    expect(nextTime('2026-12-04T12:00:00Z', now)).toMatch(/^Fr\.? 13:00$|^Fr 13:00$/)
  })

  it('maps times into the strip 08:00 to 20:00 and clamps', () => {
    expect(stripPercent('2026-12-03T07:00:00Z')).toBe(0)
    expect(stripPercent('2026-12-03T13:00:00Z')).toBe(50)
    expect(stripPercent('2026-12-03T19:00:00Z')).toBe(100)
    expect(stripPercent('2026-12-03T03:00:00Z')).toBe(0)
    expect(stripPercent('2026-12-03T22:00:00Z')).toBe(100)
  })

  it('shrinks the room name stepwise, then wraps', () => {
    expect(titleLayout('Raum 2.14')).toEqual({ size: 64, wrap: false })
    expect(titleLayout('Raum 2.14 N')).toEqual({ size: 56, wrap: false })
    expect(titleLayout('Raum 2.14 Nord')).toEqual({ size: 40, wrap: false })
    expect(titleLayout('Seminarraum Informatik Nordflügel')).toEqual({ size: 36, wrap: true })
    const sizes = ['a', 'a'.repeat(11), 'a'.repeat(13), 'a'.repeat(16), 'a'.repeat(30)].map((n) => titleLayout(n).size)
    expect([...sizes].sort((x, y) => y - x)).toEqual(sizes)
  })
})
