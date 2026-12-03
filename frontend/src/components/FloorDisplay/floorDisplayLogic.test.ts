import { describe, expect, it } from 'vitest'
import {
  clampPage,
  clockTime,
  dateLabel,
  directionView,
  paginate,
  parseFragment,
  rowsPerPage,
  sortRooms,
  statusText,
  wayText,
} from './floorDisplayLogic'
import type { FloorRoom } from '../../types/floorDisplay'

function room(name: string, extra: Partial<FloorRoom> = {}): FloorRoom {
  return { roomId: name, name, status: 'AVAILABLE', ...extra }
}

describe('natural sorting', () => {
  it('sorts digits as numbers and ignores case', () => {
    const names = sortRooms([room('A.10'), room('a.2'), room('A.1'), room('B.1'), room('A.3')]).map((r) => r.name)
    expect(names).toEqual(['A.1', 'a.2', 'A.3', 'A.10', 'B.1'])
  })

  it('does not change the given array', () => {
    const input = [room('B'), room('A')]
    sortRooms(input)
    expect(input.map((r) => r.name)).toEqual(['B', 'A'])
  })
})

describe('direction view', () => {
  it('has an arrow and a word for each of the eight directions', () => {
    expect(directionView('STRAIGHT')).toEqual({ arrow: '↑', word: 'geradeaus' })
    expect(directionView('FRONT_RIGHT')).toEqual({ arrow: '↗', word: 'vorne rechts' })
    expect(directionView('RIGHT')).toEqual({ arrow: '→', word: 'rechts' })
    expect(directionView('BACK_RIGHT')).toEqual({ arrow: '↘', word: 'hinten rechts' })
    expect(directionView('BEHIND')).toEqual({ arrow: '↓', word: 'hinter Ihnen' })
    expect(directionView('BACK_LEFT')).toEqual({ arrow: '↙', word: 'hinten links' })
    expect(directionView('LEFT')).toEqual({ arrow: '←', word: 'links' })
    expect(directionView('FRONT_LEFT')).toEqual({ arrow: '↖', word: 'vorne links' })
  })
})

describe('wayText', () => {
  it('shows meters and walking time rounded to five seconds', () => {
    expect(wayText({ direction: 'LEFT', meters: 14.2, seconds: 12 })).toBe('14 m · ca. 10 Sek.')
    expect(wayText({ direction: 'LEFT', meters: 18, seconds: 15 })).toBe('18 m · ca. 15 Sek.')
  })

  it('switches to minutes from one minute on', () => {
    expect(wayText({ direction: 'RIGHT', meters: 90, seconds: 75 })).toBe('90 m · ca. 1 Min.')
    expect(wayText({ direction: 'RIGHT', meters: 140, seconds: 120 })).toBe('140 m · ca. 2 Min.')
  })

  it('says "direkt hier" below one meter and "–" without a route', () => {
    expect(wayText({ direction: 'STRAIGHT', meters: 0, seconds: 0 })).toBe('direkt hier')
    expect(wayText(null)).toBe('–')
    expect(wayText(undefined)).toBe('–')
  })
})

describe('statusText', () => {
  it('names the state in words, not only by color', () => {
    expect(statusText('AVAILABLE')).toBe('frei')
    expect(statusText('RESERVED')).toBe('reserviert')
    expect(statusText('OCCUPIED')).toBe('belegt')
  })
})

describe('paging', () => {
  const rooms = Array.from({ length: 25 }, (_, i) => room(`A.${i + 1}`))

  it('derives the rows per page from height and row height, at least one', () => {
    expect(rowsPerPage(1000, 120)).toBe(8)
    expect(rowsPerPage(50, 120)).toBe(1)
    expect(rowsPerPage(0, 120)).toBe(1)
    expect(rowsPerPage(1000, 0)).toBe(1)
  })

  it('puts every room on exactly one page and fills the pages evenly', () => {
    const pages = paginate(rooms, 8)
    expect(pages).toHaveLength(4)
    expect(pages.map((p) => p.length)).toEqual([7, 7, 7, 4])
    expect(pages.flat().map((r) => r.name)).toEqual(rooms.map((r) => r.name))
  })

  it('has a single page when everything fits and none for an empty list', () => {
    expect(paginate(rooms.slice(0, 8), 8)).toHaveLength(1)
    expect(paginate([], 8)).toHaveLength(0)
  })

  it('keeps the current page but never beyond the last one', () => {
    expect(clampPage(2, 4)).toBe(2)
    expect(clampPage(3, 2)).toBe(1)
    expect(clampPage(5, 0)).toBe(0)
    expect(clampPage(-1, 3)).toBe(0)
  })
})

describe('address fragment', () => {
  it('reads token and interval', () => {
    expect(parseFragment('#token=abc_DEF-1&interval=20')).toEqual({ token: 'abc_DEF-1', intervalSeconds: 20, refreshSeconds: 60 })
  })

  it('uses 12 seconds by default and keeps the interval between 5 and 60 seconds', () => {
    expect(parseFragment('#token=t').intervalSeconds).toBe(12)
    expect(parseFragment('#token=t&interval=abc').intervalSeconds).toBe(12)
    expect(parseFragment('#token=t&interval=1').intervalSeconds).toBe(5)
    expect(parseFragment('#token=t&interval=600').intervalSeconds).toBe(60)
  })

  it('reads refresh independently of token and interval, with 60 seconds by default', () => {
    expect(parseFragment('#token=t').refreshSeconds).toBe(60)
    expect(parseFragment('#token=t&refresh=15')).toEqual({ token: 't', intervalSeconds: 12, refreshSeconds: 15 })
    expect(parseFragment('#refresh=15&interval=20&token=t')).toEqual({ token: 't', intervalSeconds: 20, refreshSeconds: 15 })
    expect(parseFragment('#token=t&interval=20&refresh=30')).toEqual({ token: 't', intervalSeconds: 20, refreshSeconds: 30 })
  })

  it.each([
    ['1', 5], ['5', 5], ['300', 300], ['301', 300], ['9999', 300],
    ['abc', 60], ['', 60], ['7.5', 60], ['-3', 60], ['1e2', 60], [' 15', 60],
  ])('refresh=%s gives %i seconds', (raw, expected) => {
    expect(parseFragment(`#token=t&refresh=${raw}`).refreshSeconds).toBe(expected)
  })

  it('uses the first refresh value when it is given twice', () => {
    expect(parseFragment('#token=t&refresh=20&refresh=40').refreshSeconds).toBe(20)
  })

  it('has no token when it is missing or blank', () => {
    expect(parseFragment('').token).toBeNull()
    expect(parseFragment('#token=%20').token).toBeNull()
    expect(parseFragment('#interval=20').token).toBeNull()
  })
})

describe('clock and date', () => {
  it('formats in Europe/Berlin regardless of the browser zone', () => {
    const date = new Date('2026-10-06T12:20:00Z')
    expect(clockTime(date)).toBe('14:20')
    expect(dateLabel(date)).toBe('DIENSTAG, 6. OKTOBER 2026')
  })
})
